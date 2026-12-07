package com.careerai.ats;

import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/ats")
public class AtsController {
    private final AtsService atsService;

    public AtsController(AtsService atsService) {
        this.atsService = atsService;
    }

    @PostMapping("/analyze")
    public AtsDtos.AnalysisResponse analyze(
        @AuthenticationPrincipal String userId,
        @Valid @RequestBody AtsDtos.AnalyzeRequest request
    ) {
        return atsService.analyze(UUID.fromString(userId), request);
    }

    @GetMapping("/analyses")
    public List<AtsDtos.AnalysisListItem> list(@AuthenticationPrincipal String userId) {
        return atsService.list(UUID.fromString(userId));
    }

    @GetMapping("/analyses/{analysisId}")
    public AtsDtos.AnalysisResponse get(
        @AuthenticationPrincipal String userId, @PathVariable UUID analysisId
    ) {
        return atsService.getAnalysis(UUID.fromString(userId), analysisId);
    }

    @PatchMapping("/analyses/{analysisId}/recommendations/{recommendationId}")
    public AtsDtos.RecommendationResponse updateRecommendation(
        @AuthenticationPrincipal String userId,
        @PathVariable UUID analysisId,
        @PathVariable UUID recommendationId,
        @Valid @RequestBody AtsDtos.RecommendationStatusRequest request
    ) {
        return atsService.updateRecommendation(
            UUID.fromString(userId), analysisId, recommendationId, request.status()
        );
    }
}
