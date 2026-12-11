package com.careerai.tailoring;

import com.careerai.resume.Resume;
import com.careerai.resume.ResumeRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.web.client.RestClient;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class TailoringServiceTest {
    @Mock ResumeRepository resumeRepository;
    @Mock TailoringSessionRepository sessionRepository;
    @Mock TailoringSuggestionRepository suggestionRepository;

    private final ObjectMapper mapper = new ObjectMapper();
    private TailoringService service;

    @BeforeEach
    void setUp() {
        service = new TailoringService(
            resumeRepository, sessionRepository, suggestionRepository,
            mapper, RestClient.builder(), "http://localhost:8001", ""
        );
    }

    @Test
    void cannotAccessSessionOwnedByAnotherUser() {
        UUID owner = UUID.randomUUID();
        UUID sessionId = UUID.randomUUID();
        when(sessionRepository.findByIdAndUserId(sessionId, owner)).thenReturn(Optional.empty());

        ResponseStatusException error = assertThrows(
            ResponseStatusException.class, () -> service.get(owner, sessionId)
        );

        assertEquals(HttpStatus.NOT_FOUND, error.getStatusCode());
        verifyNoInteractions(suggestionRepository);
    }

    @Test
    void rejectsUnsupportedSuggestionStatus() {
        UUID owner = UUID.randomUUID();
        TailoringSession session = session(owner);
        when(sessionRepository.findByIdAndUserIdForUpdate(session.getId(), owner)).thenReturn(Optional.of(session));

        ResponseStatusException error = assertThrows(
            ResponseStatusException.class,
            () -> service.updateSuggestionStatus(owner, session.getId(), UUID.randomUUID(), "MODIFIED")
        );

        assertEquals(HttpStatus.BAD_REQUEST, error.getStatusCode());
        verifyNoInteractions(suggestionRepository);
    }

    @Test
    void rejectsSuggestionUpdateAfterSessionWasApplied() {
        UUID owner = UUID.randomUUID();
        TailoringSession session = session(owner);
        session.markApplied();
        when(sessionRepository.findByIdAndUserIdForUpdate(session.getId(), owner)).thenReturn(Optional.of(session));

        ResponseStatusException error = assertThrows(
            ResponseStatusException.class,
            () -> service.updateSuggestionStatus(owner, session.getId(), UUID.randomUUID(), "ACCEPTED")
        );

        assertEquals(HttpStatus.CONFLICT, error.getStatusCode());
        verifyNoInteractions(suggestionRepository);
    }

    @Test
    void requiresAtLeastOneAcceptedSuggestionBeforeApplying() {
        UUID owner = UUID.randomUUID();
        TailoringSession session = session(owner);
        when(sessionRepository.findByIdAndUserIdForUpdate(session.getId(), owner)).thenReturn(Optional.of(session));
        when(resumeRepository.findByIdAndUserId(session.getResumeId(), owner))
            .thenReturn(Optional.of(resume(owner, "{\"summary\":\"Original summary\"}")));
        when(suggestionRepository.findAllBySessionIdOrderByCreatedAtAsc(session.getId()))
            .thenReturn(List.of());

        ResponseStatusException error = assertThrows(
            ResponseStatusException.class, () -> service.applyAccepted(owner, session.getId())
        );

        assertEquals(HttpStatus.BAD_REQUEST, error.getStatusCode());
        verify(resumeRepository, never()).save(any(Resume.class));
    }

    @Test
    void refusesToApplySuggestionWhenResumeTextHasChanged() {
        UUID owner = UUID.randomUUID();
        TailoringSession session = session(owner);
        Resume original = resume(owner, "{\"summary\":\"Updated summary\"}");
        TailoringSuggestion accepted = new TailoringSuggestion(
            session.getId(), "summary", "summary", "Original summary",
            "Improved summary", "Clearer wording", "Job description"
        );
        accepted.updateStatus("ACCEPTED");

        when(sessionRepository.findByIdAndUserIdForUpdate(session.getId(), owner)).thenReturn(Optional.of(session));
        when(resumeRepository.findByIdAndUserId(session.getResumeId(), owner)).thenReturn(Optional.of(original));
        when(suggestionRepository.findAllBySessionIdOrderByCreatedAtAsc(session.getId()))
            .thenReturn(List.of(accepted));

        ResponseStatusException error = assertThrows(
            ResponseStatusException.class, () -> service.applyAccepted(owner, session.getId())
        );

        assertEquals(HttpStatus.CONFLICT, error.getStatusCode());
        verify(resumeRepository, never()).save(any(Resume.class));
        assertEquals("GENERATED", session.getStatus());
    }

    @Test
    void appliesAcceptedSuggestionAsNewResumeAndPreservesOriginal() {
        UUID owner = UUID.randomUUID();
        TailoringSession session = session(owner);
        String originalJson = "{\"summary\":\"Original summary\"}";
        Resume original = resume(owner, originalJson);
        TailoringSuggestion accepted = new TailoringSuggestion(
            session.getId(), "summary", "summary", "Original summary",
            "Improved summary", "More relevant", "Relevant experience"
        );
        accepted.updateStatus("ACCEPTED");

        when(sessionRepository.findByIdAndUserIdForUpdate(session.getId(), owner)).thenReturn(Optional.of(session));
        when(resumeRepository.findByIdAndUserId(session.getResumeId(), owner)).thenReturn(Optional.of(original));
        when(suggestionRepository.findAllBySessionIdOrderByCreatedAtAsc(session.getId()))
            .thenReturn(List.of(accepted));
        when(resumeRepository.save(any(Resume.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(sessionRepository.save(any(TailoringSession.class))).thenAnswer(invocation -> invocation.getArgument(0));

        var result = service.applyAccepted(owner, session.getId());

        assertEquals("Improved summary", result.resume().content().path("summary").asText());
        assertNotEquals(original.getId(), result.resume().id());
        assertEquals(originalJson, original.getContentJson());
        assertEquals("APPLIED", session.getStatus());

        ArgumentCaptor<Resume> savedResume = ArgumentCaptor.forClass(Resume.class);
        verify(resumeRepository).save(savedResume.capture());
        assertEquals(original.getId(), savedResume.getValue().getParentResumeId());
        verify(sessionRepository).save(session);
        verify(sessionRepository).findByIdAndUserIdForUpdate(session.getId(), owner);
    }

    @Test
    void preventsASecondApplyAfterTheSessionIsAlreadyApplied() {
        UUID owner = UUID.randomUUID();
        TailoringSession session = session(owner);
        session.markApplied();
        when(sessionRepository.findByIdAndUserIdForUpdate(session.getId(), owner))
            .thenReturn(Optional.of(session));

        ResponseStatusException error = assertThrows(
            ResponseStatusException.class, () -> service.applyAccepted(owner, session.getId())
        );

        assertEquals(HttpStatus.CONFLICT, error.getStatusCode());
        verifyNoInteractions(resumeRepository, suggestionRepository);
    }

    private TailoringSession session(UUID owner) {
        return new TailoringSession(
            owner, UUID.randomUUID(), "Java Backend Engineer",
            "Java, Spring Boot and microservices", "ollama", "local-model"
        );
    }

    private Resume resume(UUID owner, String content) {
        return new Resume(owner, "Original Resume", content, "resume.pdf");
    }
}
