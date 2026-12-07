
package com.careerai.ats;

import com.fasterxml.jackson.databind.JsonNode;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

public final class AtsDtos {
    private AtsDtos() {}

    public record AnalyzeRequest(
        @NotNull UUID resumeId,
        @NotBlank @Size(max = 200) String jobTitle,
        @Size(max = 200) String companyName,
        @NotBlank @Size(min = 80, max = 20000) String jobDescription
    ) {}

    public record RecommendationStatusRequest(@NotBlank String status) {}

    public record RecommendationResponse(
        UUID id, String category, String recommendation, String sourceEvidence,
        String status, Instant createdAt
    ) {}

    public record AnalysisResponse(
        UUID id, UUID resumeId, UUID jobDescriptionId, BigDecimal overallScore,
        JsonNode result, List<RecommendationResponse> recommendations, Instant createdAt
    ) {}

    public record AnalysisListItem(
        UUID id, UUID resumeId, BigDecimal overallScore, String jobTitle,
        String companyName, Instant createdAt
    ) {}
}
