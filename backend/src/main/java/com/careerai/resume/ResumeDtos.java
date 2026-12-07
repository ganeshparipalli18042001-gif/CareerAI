package com.careerai.resume;
import com.fasterxml.jackson.databind.JsonNode;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.UUID;
public final class ResumeDtos {
    private ResumeDtos() {}
    public record SaveRequest(@NotBlank @Size(max=160) String title, JsonNode content) {}
    public record ResumeResponse(UUID id, String title, JsonNode content, String sourceFileName, Instant createdAt, Instant updatedAt) {}
    public record UploadResponse(ResumeResponse resume, String extractedText) {}
}
