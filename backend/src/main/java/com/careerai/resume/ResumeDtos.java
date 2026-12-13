package com.careerai.resume;

import com.fasterxml.jackson.databind.JsonNode;
import jakarta.validation.constraints.NotNull;

public final class ResumeDtos {
    private ResumeDtos() {}

    public record UploadResponse(String fileName, String extractedText) {}
    public record ExportRequest(@NotNull JsonNode content) {}
}
