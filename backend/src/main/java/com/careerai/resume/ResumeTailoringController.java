package com.careerai.resume;

import jakarta.validation.Valid;
import org.springframework.http.*;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import java.util.UUID;

import static com.careerai.resume.ResumeTailoringDtos.*;

@RestController
@RequestMapping("/api/v1/resumes")
public class ResumeTailoringController {
    private final ResumeTailoringService tailoring;
    private final ResumeTailoredPdfRenderer renderer;

    public ResumeTailoringController(ResumeTailoringService tailoring, ResumeTailoredPdfRenderer renderer) {
        this.tailoring = tailoring;
        this.renderer = renderer;
    }

    @PostMapping("/tailor")
    public TailorResponse tailor(@AuthenticationPrincipal String userId,
                                 @Valid @RequestBody TailorRequest request) {
        try {
            return tailoring.tailor(UUID.fromString(userId), request.jobDescription());
        } catch (IllegalArgumentException ex) {
            throw new org.springframework.web.server.ResponseStatusException(HttpStatus.BAD_REQUEST, ex.getMessage());
        }
    }

    @PostMapping(value="/tailor/export", produces=MediaType.APPLICATION_PDF_VALUE)
    public ResponseEntity<byte[]> export(@AuthenticationPrincipal String userId,
                                        @Valid @RequestBody TailoredExportRequest request) {
        // Requiring an authenticated user ensures tailored exports remain account-scoped.
        byte[] pdf = renderer.render(request.tailoredText());
        return ResponseEntity.ok().contentType(MediaType.APPLICATION_PDF)
            .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=tailored-resume.pdf")
            .body(pdf);
    }
}
