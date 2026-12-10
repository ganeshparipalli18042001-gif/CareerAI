package com.careerai.tailoring;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import java.util.List;
import java.util.UUID;

import static com.careerai.tailoring.TailoringDtos.*;

@RestController
@RequestMapping("/api/v1/tailoring")
public class TailoringController {
    private final TailoringService service;

    public TailoringController(TailoringService service) {
        this.service = service;
    }

    @PostMapping("/sessions")
    @ResponseStatus(HttpStatus.CREATED)
    public SessionResponse create(
        @AuthenticationPrincipal String userId,
        @Valid @RequestBody CreateSessionRequest request
    ) {
        return service.create(UUID.fromString(userId), request);
    }

    @GetMapping("/sessions")
    public List<SessionResponse> list(@AuthenticationPrincipal String userId) {
        return service.list(UUID.fromString(userId));
    }

    @GetMapping("/sessions/{sessionId}")
    public SessionResponse get(
        @AuthenticationPrincipal String userId,
        @PathVariable UUID sessionId
    ) {
        return service.get(UUID.fromString(userId), sessionId);
    }

    @PatchMapping("/sessions/{sessionId}/suggestions/{suggestionId}")
    public SuggestionResponse updateSuggestion(
        @AuthenticationPrincipal String userId,
        @PathVariable UUID sessionId,
        @PathVariable UUID suggestionId,
        @Valid @RequestBody SuggestionStatusRequest request
    ) {
        return service.updateSuggestionStatus(
            UUID.fromString(userId), sessionId, suggestionId, request.status()
        );
    }

    @PostMapping("/sessions/{sessionId}/apply")
    @ResponseStatus(HttpStatus.CREATED)
    public ApplyResponse applyAccepted(
        @AuthenticationPrincipal String userId,
        @PathVariable UUID sessionId
    ) {
        return service.applyAccepted(UUID.fromString(userId), sessionId);
    }
}
