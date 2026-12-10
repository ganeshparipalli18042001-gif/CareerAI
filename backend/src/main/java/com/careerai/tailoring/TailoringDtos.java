package com.careerai.tailoring;
import com.careerai.resume.ResumeDtos.ResumeResponse;
import jakarta.validation.constraints.*;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
public final class TailoringDtos {
 private TailoringDtos(){}
 public record CreateSessionRequest(@NotNull UUID resumeId,@NotBlank @Size(max=200) String jobTitle,
  @NotBlank @Size(min=80,max=20000) String jobDescription){}
 public record SuggestionStatusRequest(@NotBlank String status){}
 public record SuggestionResponse(UUID id,String targetPath,String section,String originalText,String suggestedText,
  String rationale,String evidence,String status,Instant createdAt){}
 public record SessionResponse(UUID id,UUID resumeId,String jobTitle,String jobDescription,String provider,String model,
  String status,List<SuggestionResponse> suggestions,Instant createdAt,Instant updatedAt){}
 public record ApplyResponse(ResumeResponse resume,UUID tailoringSessionId){}
}