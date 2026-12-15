package com.careerai.jobs;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import java.util.UUID;

import static com.careerai.jobs.JobDiscoveryDtos.JobSearchResponse;

@RestController
@RequestMapping("/api/v1/jobs")
public class JobDiscoveryController {
    private final JobDiscoveryService service;
    public JobDiscoveryController(JobDiscoveryService service) { this.service = service; }

    @GetMapping("/recommendations")
    public JobSearchResponse recommendations(@AuthenticationPrincipal String userId,
        @RequestParam(defaultValue = "ALL") String track,
        @RequestParam(defaultValue = "India") String location) {
        return service.search(UUID.fromString(userId), track, location);
    }
}
