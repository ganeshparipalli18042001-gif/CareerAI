package com.careerai.resume;

import com.fasterxml.jackson.databind.JsonNode;
import jakarta.validation.constraints.NotNull;

public final class ResumeDtos {
    private ResumeDtos() {}
    public record UploadResponse(String title, String fileName, String extractedText,
                                 int characters, String contentType, boolean isPrimary) {}
    public record ExportRequest(@NotNull JsonNode content) {}
}