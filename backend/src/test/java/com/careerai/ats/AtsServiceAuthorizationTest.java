package com.careerai.ats;

import com.careerai.resume.ResumeRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.client.RestClient;
import org.springframework.web.server.ResponseStatusException;

import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

class AtsServiceAuthorizationTest {
    private ResumeRepository resumeRepository;
    private JobDescriptionRepository jobDescriptionRepository;
    private AtsAnalysisRepository analysisRepository;
    private AtsRecommendationRepository recommendationRepository;
    private AtsService service;

    @BeforeEach
    void setUp() {
        resumeRepository = mock(ResumeRepository.class);
        jobDescriptionRepository = mock(JobDescriptionRepository.class);
        analysisRepository = mock(AtsAnalysisRepository.class);
        recommendationRepository = mock(AtsRecommendationRepository.class);

        RestClient.Builder builder = mock(RestClient.Builder.class);
        when(builder.baseUrl(anyString())).thenReturn(builder);
        when(builder.build()).thenReturn(mock(RestClient.class));

        service = new AtsService(
            resumeRepository,
            jobDescriptionRepository,
            analysisRepository,
            recommendationRepository,
            new ObjectMapper(),
            builder,
            "http://localhost:8001"
        );
    }

    @Test
    void analyzeRejectsResumeOwnedByAnotherUser() {
        UUID currentUser = UUID.randomUUID();
        UUID anotherUsersResume = UUID.randomUUID();
        when(resumeRepository.findByIdAndUserId(anotherUsersResume, currentUser))
            .thenReturn(Optional.empty());

        var request = new AtsDtos.AnalyzeRequest(
            anotherUsersResume,
            "Java Backend Developer",
            null,
            "A sufficiently detailed job description with Java and Spring Boot requirements."
        );

        ResponseStatusException error = assertThrows(
            ResponseStatusException.class,
            () -> service.analyze(currentUser, request)
        );

        assertEquals(HttpStatus.NOT_FOUND, error.getStatusCode());
        verify(resumeRepository).findByIdAndUserId(anotherUsersResume, currentUser);
        verifyNoInteractions(jobDescriptionRepository, analysisRepository, recommendationRepository);
    }

    @Test
    void getAnalysisRejectsAnalysisOwnedByAnotherUser() {
        UUID currentUser = UUID.randomUUID();
        UUID anotherUsersAnalysis = UUID.randomUUID();
        when(analysisRepository.findByIdAndUserId(anotherUsersAnalysis, currentUser))
            .thenReturn(Optional.empty());

        ResponseStatusException error = assertThrows(
            ResponseStatusException.class,
            () -> service.getAnalysis(currentUser, anotherUsersAnalysis)
        );

        assertEquals(HttpStatus.NOT_FOUND, error.getStatusCode());
        verify(analysisRepository).findByIdAndUserId(anotherUsersAnalysis, currentUser);
        verifyNoInteractions(recommendationRepository);
    }

    @Test
    void updateRecommendationRejectsAnalysisOwnedByAnotherUser() {
        UUID currentUser = UUID.randomUUID();
        UUID anotherUsersAnalysis = UUID.randomUUID();
        UUID recommendationId = UUID.randomUUID();
        when(analysisRepository.findByIdAndUserId(anotherUsersAnalysis, currentUser))
            .thenReturn(Optional.empty());

        ResponseStatusException error = assertThrows(
            ResponseStatusException.class,
            () -> service.updateRecommendation(
                currentUser, anotherUsersAnalysis, recommendationId, "ACCEPTED"
            )
        );

        assertEquals(HttpStatus.NOT_FOUND, error.getStatusCode());
        verify(analysisRepository).findByIdAndUserId(anotherUsersAnalysis, currentUser);
        verifyNoInteractions(recommendationRepository);
    }
}
