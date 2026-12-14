package com.careerai.resume;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public final class ResumeTailoringDtos {
    private ResumeTailoringDtos() {}
    public record TailorRequest(@NotBlank @Size(min=80, max=20000) String jobDescription) {}
    public record TailorResponse(String tailoredText, java.util.List<String> matchedTerms,
                                 String note) {}
    public record TailoredExportRequest(@NotBlank @Size(min=30, max=30000) String tailoredText) {}
}
