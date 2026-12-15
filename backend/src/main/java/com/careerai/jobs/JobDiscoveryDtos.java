package com.careerai.jobs;

import java.util.List;

public final class JobDiscoveryDtos {
    private JobDiscoveryDtos() {}
    public record ProfileSummary(List<String> skills, List<String> tracks, String experienceLabel) {}
    public record JobListing(String id, String title, String company, String location, String description,
                             String applyUrl, String postedAt, Double salaryMin, Double salaryMax,
                             String salaryCurrency, String source, int matchScore, List<String> matchedSkills,
                             String matchedTrack) {}
    public record JobSearchResponse(ProfileSummary profile, List<JobListing> jobs, String provider,
                                    boolean providerConfigured, String message, int searchedQueries) {}
}
