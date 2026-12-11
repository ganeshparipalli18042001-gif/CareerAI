package com.careerai.tailoring;

import com.careerai.resume.Resume;
import com.careerai.resume.ResumeDtos.ResumeResponse;
import com.careerai.resume.ResumeRepository;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.server.ResponseStatusException;

import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static com.careerai.tailoring.TailoringDtos.*;

@Service
public class TailoringService {
    private static final Pattern EXPERIENCE_PATH = Pattern.compile("experience\\.(\\d+)\\.description");
    private static final Pattern PROJECT_PATH = Pattern.compile("projects\\.(\\d+)\\.description");

    private final ResumeRepository resumeRepository;
    private final TailoringSessionRepository sessionRepository;
    private final TailoringSuggestionRepository suggestionRepository;
    private final ObjectMapper mapper;
    private final RestClient aiClient;

    public TailoringService(
        ResumeRepository resumeRepository,
        TailoringSessionRepository sessionRepository,
        TailoringSuggestionRepository suggestionRepository,
        ObjectMapper mapper,
        RestClient.Builder restClientBuilder,
        @Value("${app.ai-service.url:http://localhost:8001}") String aiServiceUrl,
        @Value("${app.ai-service.api-key:}") String aiServiceApiKey
    ) {
        this.resumeRepository = resumeRepository;
        this.sessionRepository = sessionRepository;
        this.suggestionRepository = suggestionRepository;
        this.mapper = mapper;
        RestClient.Builder clientBuilder = restClientBuilder.baseUrl(aiServiceUrl);
        if (aiServiceApiKey != null && !aiServiceApiKey.isBlank()) {
            clientBuilder.defaultHeader("X-Internal-Api-Key", aiServiceApiKey);
        }
        this.aiClient = clientBuilder.build();
    }

    @Transactional
    public SessionResponse create(UUID userId, CreateSessionRequest request) {
        Resume resume = resumeRepository.findByIdAndUserId(request.resumeId(), userId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Resume not found"));
        if (resume.getContentJson().length() < 30) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Add resume details before tailoring");
        }

        JsonNode result;
        try {
            result = aiClient.post()
                .uri("/api/v1/ai/tailor-resume")
                .body(Map.of(
                    "resumeText", resume.getContentJson(),
                    "jobDescription", request.jobDescription().trim()
                ))
                .retrieve()
                .body(JsonNode.class);
        } catch (RestClientException ex) {
            throw new ResponseStatusException(
                HttpStatus.SERVICE_UNAVAILABLE,
                "CareerAI AI service is unavailable. Check the configured FastAPI service.",
                ex
            );
        }

        if (result == null || !result.path("suggestions").isArray()) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "AI service returned invalid tailoring suggestions");
        }

        String provider = result.path("provider").asText("unknown");
        String model = result.path("model").asText("unknown");
        TailoringSession session = sessionRepository.save(new TailoringSession(
            userId, resume.getId(), request.jobTitle().trim(), request.jobDescription().trim(), provider, model
        ));

        for (JsonNode item : result.path("suggestions")) {
            String target = item.path("targetPath").asText("");
            if (!isAllowedTarget(target)) continue;
            suggestionRepository.save(new TailoringSuggestion(
                session.getId(),
                target,
                item.path("section").asText("general"),
                item.path("originalText").asText(""),
                item.path("suggestedText").asText(""),
                item.path("rationale").asText(""),
                item.path("evidence").asText("")
            ));
        }
        return get(userId, session.getId());
    }

    @Transactional(readOnly = true)
    public List<SessionResponse> list(UUID userId) {
        return sessionRepository.findAllByUserIdOrderByCreatedAtDesc(userId).stream()
            .map(session -> toResponse(session)).toList();
    }

    @Transactional(readOnly = true)
    public SessionResponse get(UUID userId, UUID sessionId) {
        TailoringSession session = ownedSession(userId, sessionId);
        return toResponse(session);
    }

    @Transactional
    public SuggestionResponse updateSuggestionStatus(
        UUID userId, UUID sessionId, UUID suggestionId, String requestedStatus
    ) {
        TailoringSession session = ownedSessionForUpdate(userId, sessionId);
        if ("APPLIED".equals(session.getStatus())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "This tailoring session has already been applied");
        }
        String status = requestedStatus == null ? "" : requestedStatus.trim().toUpperCase(Locale.ROOT);
        if (!Set.of("PENDING", "ACCEPTED", "REJECTED").contains(status)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Status must be PENDING, ACCEPTED or REJECTED");
        }
        TailoringSuggestion suggestion = suggestionRepository.findByIdAndSessionId(suggestionId, sessionId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Suggestion not found"));
        suggestion.updateStatus(status);
        return toSuggestion(suggestionRepository.save(suggestion));
    }

    @Transactional
    public ApplyResponse applyAccepted(UUID userId, UUID sessionId) {
        TailoringSession session = ownedSessionForUpdate(userId, sessionId);
        if ("APPLIED".equals(session.getStatus())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "This tailoring session has already been applied");
        }
        Resume original = resumeRepository.findByIdAndUserId(session.getResumeId(), userId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Original resume not found"));

        List<TailoringSuggestion> accepted = suggestionRepository
            .findAllBySessionIdOrderByCreatedAtAsc(sessionId).stream()
            .filter(s -> "ACCEPTED".equals(s.getStatus())).toList();
        if (accepted.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Accept at least one suggestion before creating a tailored version");
        }

        try {
            JsonNode parsed = mapper.readTree(original.getContentJson());
            if (!(parsed instanceof ObjectNode content)) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "Resume content is not a JSON object");
            }
            for (TailoringSuggestion suggestion : accepted) {
                applySuggestion(content, suggestion);
            }
            String tailoredJson = mapper.writeValueAsString(content);
            String title = original.getTitle() + " - Tailored";
            if (title.length() > 160) title = title.substring(0, 160);
            Resume tailored = resumeRepository.save(new Resume(
                userId, title, tailoredJson, original.getSourceFileName(), original.getId()
            ));
            session.markApplied();
            sessionRepository.save(session);
            ResumeResponse response = new ResumeResponse(
                tailored.getId(), tailored.getTitle(), mapper.readTree(tailored.getContentJson()),
                tailored.getSourceFileName(), tailored.getCreatedAt(), tailored.getUpdatedAt()
            );
            return new ApplyResponse(response, session.getId());
        } catch (ResponseStatusException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Could not create the tailored resume version", ex);
        }
    }

    private void applySuggestion(ObjectNode content, TailoringSuggestion suggestion) {
        String target = suggestion.getTargetPath();
        if ("summary".equals(target)) {
            String current = content.path("summary").asText("");
            verifyOriginal(current, suggestion);
            content.put("summary", suggestion.getSuggestedText());
            return;
        }

        Matcher matcher = EXPERIENCE_PATH.matcher(target);
        String collection = "experience";
        if (!matcher.matches()) {
            matcher = PROJECT_PATH.matcher(target);
            collection = "projects";
        }
        if (!matcher.matches()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Unsupported suggestion target");
        }

        int index = Integer.parseInt(matcher.group(1));
        JsonNode itemsNode = content.path(collection);
        if (!(itemsNode instanceof ArrayNode items) || index >= items.size()
            || !(items.get(index) instanceof ObjectNode item)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Resume section changed; regenerate suggestions");
        }
        String current = item.path("description").asText("");
        verifyOriginal(current, suggestion);
        item.put("description", suggestion.getSuggestedText());
    }

    private void verifyOriginal(String current, TailoringSuggestion suggestion) {
        if (!Objects.equals(current, suggestion.getOriginalText())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Resume content changed; regenerate suggestions before applying");
        }
    }

    private boolean isAllowedTarget(String target) {
        return "summary".equals(target)
            || EXPERIENCE_PATH.matcher(target).matches()
            || PROJECT_PATH.matcher(target).matches();
    }

    private TailoringSession ownedSession(UUID userId, UUID sessionId) {
        return sessionRepository.findByIdAndUserId(sessionId, userId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Tailoring session not found"));
    }

    private TailoringSession ownedSessionForUpdate(UUID userId, UUID sessionId) {
        return sessionRepository.findByIdAndUserIdForUpdate(sessionId, userId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Tailoring session not found"));
    }

    private SessionResponse toResponse(TailoringSession session) {
        List<SuggestionResponse> suggestions = suggestionRepository
            .findAllBySessionIdOrderByCreatedAtAsc(session.getId()).stream()
            .map(this::toSuggestion).toList();
        return new SessionResponse(
            session.getId(), session.getResumeId(), session.getJobTitle(), session.getJobDescription(),
            session.getProvider(), session.getModel(), session.getStatus(), suggestions,
            session.getCreatedAt(), session.getUpdatedAt()
        );
    }

    private SuggestionResponse toSuggestion(TailoringSuggestion s) {
        return new SuggestionResponse(
            s.getId(), s.getTargetPath(), s.getSection(), s.getOriginalText(), s.getSuggestedText(),
            s.getRationale(), s.getEvidence(), s.getStatus(), s.getCreatedAt()
        );
    }
}
