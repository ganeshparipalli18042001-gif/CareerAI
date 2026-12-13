package com.careerai.ats;

import com.fasterxml.jackson.databind.JsonNode;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.server.ResponseStatusException;

import java.util.Map;

@Service
public class AtsService {
    private final RestClient aiClient;

    public AtsService(RestClient.Builder builder,
        @Value("${app.ai-service.url:http://localhost:8001}") String aiServiceUrl) {
        this.aiClient = builder.baseUrl(aiServiceUrl).build();
    }

    public AtsDtos.AnalysisResponse analyze(AtsDtos.AnalyzeRequest request) {
        JsonNode result;
        try {
            result = aiClient.post()
                .uri("/api/v1/ats/analyze")
                .body(Map.of("resumeText", request.resumeText(),
                    "jobDescription", request.jobDescription()))
                .retrieve()
                .body(JsonNode.class);
        } catch (RestClientException ex) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                "CareerAI AI service is unavailable. Please try again later.", ex);
        }
        if (result == null || !result.has("overallScore")) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY,
                "AI service returned an invalid analysis response");
        }
        return new AtsDtos.AnalysisResponse(result);
    }
}
