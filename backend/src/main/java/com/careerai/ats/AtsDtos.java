package com.careerai.ats;

import com.fasterxml.jackson.databind.JsonNode;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public final class AtsDtos {
    private AtsDtos() {}

    public record AnalyzeRequest(
        @NotBlank @Size(min = 30, max = 30000) String resumeText,
        @NotBlank @Size(max = 200) String jobTitle,
        @Size(max = 200) String companyName,
        @NotBlank @Size(min = 80, max = 20000) String jobDescription
    ) {}

    public record AnalysisResponse(JsonNode result) {}
}
