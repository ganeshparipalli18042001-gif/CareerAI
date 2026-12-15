package com.careerai.jobs;

import com.careerai.resume.PrimaryResume;
import com.careerai.resume.ResumeService;
import com.fasterxml.jackson.databind.JsonNode;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.util.UriComponentsBuilder;

import java.net.URI;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static com.careerai.jobs.JobDiscoveryDtos.*;

@Service
public class JobDiscoveryService {
    private static final Map<String, List<String>> TRACK_SKILLS = Map.of(
        "BACKEND", List.of("java", "spring boot", "spring", "microservices", "rest api", "restful", "hibernate", "jpa", "postgresql", "mysql", "kafka", "rabbitmq", "python", "node.js", "express", "c#", ".net", "go", "golang", "ruby", "django", "fastapi"),
        "FRONTEND", List.of("react", "react.js", "javascript", "typescript", "angular", "vue", "html", "css", "next.js", "redux", "tailwind"),
        "FULL_STACK", List.of("full stack", "fullstack", "react", "react.js", "angular", "vue", "javascript", "typescript", "java", "spring boot", "node.js", "express", "python", "django", "fastapi", ".net")
    );
    private static final List<String> SKILL_DICTIONARY = List.of(
        "spring boot", "microservices", "javascript", "typescript", "postgresql", "rabbitmq", "react.js", "next.js",
        "node.js", "express", "hibernate", "angular", "tailwind", "kafka", "python", "java", "spring", "react",
        "redux", "docker", "kubernetes", "aws", "azure", "gcp", "mysql", "mongodb", "redis", "html", "css",
        "c#", ".net", "golang", "go", "ruby", "django", "fastapi", "flask", "terraform", "jenkins", "graphql"
    );
    private static final Pattern YEARS = Pattern.compile("(?i)(\\d+(?:\\.\\d+)?)\\s*\\+?\\s*years?\\s+(?:of\\s+)?(?:experience|exp)");
    private static final Pattern REQUIRED_YEARS = Pattern.compile("(?i)(\\d+(?:\\.\\d+)?)\\s*(?:-|to)\\s*\\d+(?:\\.\\d+)?\\s*(?:years?|yrs?)|(?i)(\\d+(?:\\.\\d+)?)\\s*\\+?\\s*(?:years?|yrs?)\\s+(?:of\\s+)?(?:experience|exp)");
    private final ResumeService resumes;
    private final RestClient restClient;
    private final String appId;
    private final String appKey;

    public JobDiscoveryService(ResumeService resumes, RestClient.Builder builder,
        @Value("${ADZUNA_APP_ID:}") String appId, @Value("${ADZUNA_APP_KEY:}") String appKey) {
        this.resumes = resumes;
        this.restClient = builder.build();
        this.appId = appId;
        this.appKey = appKey;
    }

    public JobSearchResponse search(UUID userId, String requestedTrack, String location) {
        PrimaryResume resume = resumes.getPrimaryFile(userId);
        String text = resume.getParsedText().toLowerCase(Locale.ROOT);
        List<String> skills = SKILL_DICTIONARY.stream().filter(s -> containsSkill(text, s)).toList();
        if (skills.isEmpty()) throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_ENTITY,
            "We couldn't identify technical skills in your saved resume. Update your resume with your technology stack and try again.");

        String track = requestedTrack == null ? "ALL" : requestedTrack.trim().toUpperCase(Locale.ROOT);
        if (!Set.of("ALL", "BACKEND", "FRONTEND", "FULL_STACK").contains(track))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Track must be ALL, BACKEND, FRONTEND or FULL_STACK.");

        List<String> detectedTracks = List.of("BACKEND", "FRONTEND", "FULL_STACK").stream()
            .filter(t -> TRACK_SKILLS.get(t).stream().anyMatch(s -> skills.contains(s))).toList();
        List<String> tracks = track.equals("ALL") ? detectedTracks : List.of(track);
        if (tracks.isEmpty()) tracks = List.of("BACKEND", "FRONTEND", "FULL_STACK");

        String experience = extractExperience(text);
        ProfileSummary profile = new ProfileSummary(skills, detectedTracks, experience);
        if (appId.isBlank() || appKey.isBlank()) {
            return new JobSearchResponse(profile, List.of(), "Adzuna", false,
                "Job discovery is ready, but live listings are not configured yet. Add ADZUNA_APP_ID and ADZUNA_APP_KEY to the backend environment to enable India job search.", 0);
        }

        List<String> queries = buildQueries(tracks, skills);
        Map<String, JobListing> unique = new LinkedHashMap<>();
        int searched = 0;
        for (String query : queries) {
            try {
                JsonNode payload = fetch(query, location == null || location.isBlank() ? "India" : location.trim());
                searched++;
                JsonNode results = payload.path("results");
                if (!results.isArray()) continue;
                for (JsonNode ad : results) {
                    JobListing listing = mapJob(ad, skills, tracks, extractExperienceYears(text));
                    if (listing == null || listing.matchScore() < 18) continue;
                    unique.merge(listing.id(), listing, (a, b) -> a.matchScore() >= b.matchScore() ? a : b);
                }
            } catch (Exception ex) {
                // Continue other search terms so one provider query cannot fail the entire discovery request.
            }
        }
        List<JobListing> jobs = unique.values().stream()
            .sorted(Comparator.comparingInt(JobListing::matchScore).reversed()
                .thenComparing(JobListing::postedAt, Comparator.nullsLast(Comparator.reverseOrder())))
            .limit(60).toList();
        String message = jobs.isEmpty()
            ? "No sufficiently relevant listings were returned for this resume. Try All tracks or a nearby location."
            : "Found " + jobs.size() + " relevant jobs. Rankings use resume skills and job-description evidence, not title alone.";
        return new JobSearchResponse(profile, jobs, "Adzuna", true, message, searched);
    }

    private JsonNode fetch(String query, String location) {
        URI uri = UriComponentsBuilder.fromUriString("https://api.adzuna.com/v1/api/jobs/in/search/1")
            .queryParam("app_id", appId).queryParam("app_key", appKey)
            .queryParam("results_per_page", 30).queryParam("what", query)
            .queryParam("where", location).queryParam("content-type", "application/json").build().encode().toUri();
        return restClient.get().uri(uri).retrieve().body(JsonNode.class);
    }

    private JobListing mapJob(JsonNode ad, List<String> skills, List<String> tracks, Double candidateYears) {
        String title = ad.path("title").asText("");
        String description = ad.path("description").asText("");
        if (title.isBlank()) return null;
        String haystack = (title + " " + description).toLowerCase(Locale.ROOT);
        List<String> matched = skills.stream().filter(s -> containsSkill(haystack, s)).toList();
        String matchedTrack = tracks.stream().filter(t -> TRACK_SKILLS.getOrDefault(t, List.of()).stream()
            .anyMatch(s -> containsSkill(haystack, s))).findFirst().orElse("");
        int score = Math.min(100, matched.size() * 12 + (matchedTrack.isBlank() ? 0 : 16)
            + (containsAny(title.toLowerCase(Locale.ROOT), "software engineer", "software developer", "sde", "backend", "frontend", "full stack", "fullstack") ? 8 : 0));
        Double requiredYears = extractRequiredYears(haystack);
        if (candidateYears != null && requiredYears != null) {
            if (requiredYears > candidateYears + 1.0) score -= 15;
            else if (candidateYears >= requiredYears) score += 5;
        }
        if (containsAny(title.toLowerCase(Locale.ROOT), "senior", "lead", "principal", "staff")
            && candidateYears != null && candidateYears < 5.0) score -= 12;
        score = Math.max(0, Math.min(100, score));
        String id = ad.path("id").asText(ad.path("redirect_url").asText(title + "|" + ad.path("company").path("display_name").asText("")));
        String posted = ad.path("created").asText("");
        if (!posted.isBlank()) {
            try { posted = DateTimeFormatter.ISO_LOCAL_DATE.format(Instant.parse(posted).atOffset(ZoneOffset.UTC)); }
            catch (Exception ignored) { }
        }
        JsonNode companyNode = ad.path("company");
        JsonNode locationNode = ad.path("location");
        double min = ad.path("salary_min").asDouble(0), max = ad.path("salary_max").asDouble(0);
        return new JobListing(id, title, companyNode.path("display_name").asText("Company not listed"),
            locationNode.path("display_name").asText("Location not listed"), description,
            ad.path("redirect_url").asText(""), posted, min > 0 ? min : null, max > 0 ? max : null,
            "INR", "Adzuna", score, matched, matchedTrack);
    }

    private List<String> buildQueries(List<String> tracks, List<String> skills) {
        LinkedHashSet<String> queries = new LinkedHashSet<>();
        String primary = skills.stream().filter(s -> Set.of("java", "python", "c#", ".net", "go", "golang", "ruby", "javascript", "typescript", "react", "angular", "node.js").contains(s))
            .findFirst().orElse(skills.get(0));
        for (String track : tracks) {
            switch (track) {
                case "BACKEND" -> {
                    queries.add(primary + " backend");
                    queries.add(primary + " software engineer");
                    queries.add(primary + " developer");
                    queries.add("backend software engineer " + primary);
                    for (String s : skills) if (Set.of("spring boot", "microservices", "django", "fastapi", "node.js", ".net").contains(s)) queries.add(s + " developer");
                }
                case "FRONTEND" -> {
                    for (String s : skills) if (Set.of("react", "react.js", "angular", "vue", "javascript", "typescript").contains(s)) {
                        queries.add(s + " developer"); queries.add(s + " frontend software engineer");
                    }
                    queries.add("frontend software engineer");
                }
                case "FULL_STACK" -> {
                    queries.add(primary + " full stack developer");
                    queries.add(primary + " full stack software engineer");
                    queries.add("full stack software engineer");
                }
            }
        }
        return queries.stream().limit(10).toList();
    }

    private static boolean containsSkill(String text, String skill) {
        if (skill.equals("go")) return Pattern.compile("(?i)\\bgo\\b").matcher(text).find();
        return Pattern.compile("(?i)(?<![a-z0-9])" + Pattern.quote(skill) + "(?![a-z0-9])").matcher(text).find();
    }
    private static boolean containsAny(String text, String... values) {
        return Arrays.stream(values).anyMatch(text::contains);
    }
    private static String extractExperience(String text) {
        Double years = extractExperienceYears(text);
        return years == null ? "Not clearly stated" : years + " years (resume estimate)";
    }
    private static Double extractExperienceYears(String text) {
        Matcher m = YEARS.matcher(text);
        if (!m.find()) return null;
        try { return Double.parseDouble(m.group(1)); } catch (NumberFormatException ignored) { return null; }
    }
    private static Double extractRequiredYears(String text) {
        Matcher m = REQUIRED_YEARS.matcher(text);
        if (!m.find()) return null;
        String value = m.group(1) != null ? m.group(1) : m.group(2);
        try { return Double.parseDouble(value); } catch (NumberFormatException ignored) { return null; }
    }
}
