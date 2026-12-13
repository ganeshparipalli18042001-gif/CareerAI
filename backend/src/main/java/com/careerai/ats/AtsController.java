package com.careerai.ats;

import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/ats")
public class AtsController {
    private final AtsService atsService;

    public AtsController(AtsService atsService) { this.atsService = atsService; }

    @PostMapping("/analyze")
    public AtsDtos.AnalysisResponse analyze(@Valid @RequestBody AtsDtos.AnalyzeRequest request) {
        return atsService.analyze(request);
    }
}
