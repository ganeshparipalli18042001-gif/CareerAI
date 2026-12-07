package com.careerai.ats;

import com.careerai.resume.Resume;
import com.careerai.resume.ResumeRepository;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;

@Service
public class AtsService {
    private final ResumeRepository resumeRepository;
    private final JobDescriptionRepository jobDescriptionRepository;
    private final AtsAnalysisRepository analysisRepository;
    private final AtsRecommendationRepository recommendationRepository;
    private final ObjectMapper mapper;
    private final RestClient aiClient;

    public AtsService(
        ResumeRepository resumeRepository,
        JobDescriptionRepository jobDescriptionRepository,
        AtsAnalysisRepository analysisRepository,
        AtsRecommendationRepository recommendationRepository,
        ObjectMapper mapper,
        RestClient.Builder restClientBuilder,
        @Value("${app.ai-service.url:http://localhost:8001}") String aiServiceUrl
    ) {
        this.resumeRepository = resumeRepository;
        this.jobDescriptionRepository = jobDescriptionRepository;
        this.analysisRepository = analysisRepository;
        this.recommendationRepository = recommendationRepository;
        this.mapper = mapper;
        this.aiClient = restClientBuilder.baseUrl(aiServiceUrl).build();
    }

    @Transactional
    public AtsDtos.AnalysisResponse analyze(UUID userId, AtsDtos.AnalyzeRequest request) {
        Resume resume = resumeRepository.findByIdAndUserId(request.resumeId(), userId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Resume not found"));

        String resumeText = extractResumeText(resume.getContentJson());
        if (resumeText.length() < 30) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                "This resume has insufficient text. Add resume details and save before analysis.");
        }

        JsonNode result;
        try {
            result = aiClient.post()
                .uri("/api/v1/ats/analyze")
                .body(Map.of("resumeText", resumeText, "jobDescription", request.jobDescription()))
                .retrieve()
                .body(JsonNode.class);
        } catch (RestClientException ex) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                "CareerAI AI service is unavailable. Check that FastAPI is running on port 8001.", ex);
        }

        if (result == null || !result.has("overallScore")) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "AI service returned an invalid analysis response");
        }

        JobDescription job = jobDescriptionRepository.save(new JobDescription(
            userId, request.jobTitle().trim(),
            request.companyName() == null ? null : request.companyName().trim(),
            request.jobDescription().trim()
        ));

        double score = result.path("overallScore").asDouble();
        AtsAnalysis analysis = analysisRepository.save(
            new AtsAnalysis(userId, resume.getId(), job.getId(), score, result)
        );

        JsonNode recs = result.path("recommendations");
        if (recs.isArray()) {
            for (JsonNode item : recs) {
                recommendationRepository.save(new AtsRecommendation(
                    analysis.getId(),
                    item.path("category").asText("GENERAL"),
                    item.path("recommendation").asText("Review this resume section."),
                    item.path("sourceEvidence").asText("")
                ));
            }
        }
        return getAnalysis(userId, analysis.getId());
    }

    @Transactional(readOnly = true)
    public List<AtsDtos.AnalysisListItem> list(UUID userId) {
        return analysisRepository.findAllByUserIdOrderByCreatedAtDesc(userId).stream().map(a -> {
            JobDescription job = jobDescriptionRepository.findById(a.getJobDescriptionId()).orElse(null);
            return new AtsDtos.AnalysisListItem(
                a.getId(), a.getResumeId(), a.getOverallScore(),
                job == null ? "Job description" : job.getTitle(),
                job == null ? null : job.getCompanyName(), a.getCreatedAt()
            );
        }).toList();
    }

    @Transactional(readOnly = true)
    public AtsDtos.AnalysisResponse getAnalysis(UUID userId, UUID analysisId) {
        AtsAnalysis analysis = analysisRepository.findByIdAndUserId(analysisId, userId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Analysis not found"));
        List<AtsDtos.RecommendationResponse> recs =
            recommendationRepository.findAllByAnalysisIdOrderByCreatedAtAsc(analysisId).stream()
                .map(this::toRecommendation).toList();
        return new AtsDtos.AnalysisResponse(
            analysis.getId(), analysis.getResumeId(), analysis.getJobDescriptionId(),
            analysis.getOverallScore(), analysis.getAnalysisResult(), recs, analysis.getCreatedAt()
        );
    }

    @Transactional
    public AtsDtos.RecommendationResponse updateRecommendation(
        UUID userId, UUID analysisId, UUID recommendationId, String requestedStatus
    ) {
        AtsAnalysis analysis = analysisRepository.findByIdAndUserId(analysisId, userId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Analysis not found"));
        String status = requestedStatus == null ? "" : requestedStatus.trim().toUpperCase(Locale.ROOT);
        if (!Set.of("PENDING", "ACCEPTED", "REJECTED").contains(status)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Status must be PENDING, ACCEPTED or REJECTED");
        }
        AtsRecommendation recommendation = recommendationRepository
            .findByIdAndAnalysisId(recommendationId, analysis.getId())
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Recommendation not found"));
        recommendation.updateStatus(status);
        return toRecommendation(recommendationRepository.save(recommendation));
    }

    private AtsDtos.RecommendationResponse toRecommendation(AtsRecommendation r) {
        return new AtsDtos.RecommendationResponse(
            r.getId(), r.getCategory(), r.getRecommendation(), r.getSourceEvidence(),
            r.getStatus(), r.getCreatedAt()
        );
    }

    private String extractResumeText(String contentJson) {
        try {
            JsonNode root = mapper.readTree(contentJson);
            String rawText = root.path("rawText").asText("");
            if (rawText.isBlank()) {
                StringBuilder text = new StringBuilder();
                append(text, root.path("fullName"));
                append(text, root.path("summary"));
                append(text, root.path("skills"));
                append(text, root.path("experience"));
                append(text, root.path("education"));
                append(text, root.path("projects"));
                rawText = text.toString();
            }
            return rawText.length() > 30000 ? rawText.substring(0, 30000) : rawText;
        } catch (Exception ex) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Saved resume content could not be read");
        }
    }

    private void append(StringBuilder target, JsonNode node) {
        if (node == null || node.isMissingNode() || node.isNull()) return;
        if (node.isValueNode()) target.append(node.asText()).append('\n');
        else if (node.isArray()) node.forEach(n -> append(target, n));
        else if (node.isObject()) node.fields().forEachRemaining(e -> {
            target.append(e.getKey()).append(": ");
            append(target, e.getValue());
        });
    }
}
