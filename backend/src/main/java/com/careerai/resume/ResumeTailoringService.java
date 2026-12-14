package com.careerai.resume;

import org.springframework.stereotype.Service;
import java.util.*;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * Evidence-preserving tailoring: it never creates or rewrites resume claims.
 * It only prioritizes existing bullet points inside their existing sections
 * according to vocabulary already present in the supplied job description.
 */
@Service
public class ResumeTailoringService {
    private static final Pattern WORD = Pattern.compile("[A-Za-z][A-Za-z0-9+#.-]{2,}");
    private static final Set<String> STOP = Set.of("the","and","for","with","you","your","our","are","will","can","have","has","from","this","that","their","they","who","what","when","where","why","how","into","within","across","about","role","team","work","working","years","year","experience","strong","good","ability","required","preferred","must","should","responsibilities","responsible","requirements","skills","skill","knowledge","including","using","used","use","build","develop","design","support","ensure","job","description","candidate","ideal","looking","seeking");
    private static final Set<String> HEADINGS = Set.of("PROFESSIONAL SUMMARY","SUMMARY","TECHNICAL SKILLS","SKILLS","WORK EXPERIENCE","EXPERIENCE","PROJECTS","EDUCATION","CERTIFICATIONS & AWARDS","CERTIFICATIONS","AWARDS");

    private final ResumeService resumes;
    public ResumeTailoringService(ResumeService resumes) { this.resumes = resumes; }

    public ResumeTailoringDtos.TailorResponse tailor(UUID userId, String jd) {
        String source = resumes.getPrimary(userId).extractedText();
        Set<String> terms = WORD.matcher(jd.toLowerCase(Locale.ROOT)).results()
            .map(m -> m.group().replaceAll("^[.-]+|[.-]+$", ""))
            .filter(w -> w.length() > 2 && !STOP.contains(w))
            .collect(Collectors.toCollection(LinkedHashSet::new));
        if (terms.isEmpty()) throw new IllegalArgumentException("The job description does not contain enough usable terms.");
        List<String> matched = terms.stream().filter(t -> source.toLowerCase(Locale.ROOT).contains(t)).limit(40).toList();
        String[] lines = source.replace("\r\n","\n").replace('\r','\n').split("\n",-1);
        List<String> result = new ArrayList<>();
        List<String> bullets = new ArrayList<>();
        for (String line : lines) {
            if (isHeading(line)) {
                flush(bullets, result, terms);
                result.add(line);
            } else if (isBullet(line)) {
                bullets.add(line);
            } else {
                flush(bullets, result, terms);
                result.add(line);
            }
        }
        flush(bullets, result, terms);
        return new ResumeTailoringDtos.TailorResponse(String.join("\n", result), matched,
            "Existing resume wording and facts are preserved. Only bullet-point order within each section is prioritized against the job description. Review before exporting.");
    }

    private static boolean isHeading(String line) {
        String normalized = line.trim().replaceAll("[:：]$", "").toUpperCase(Locale.ROOT);
        return HEADINGS.contains(normalized);
    }
    private static boolean isBullet(String line) {
        String s = line.stripLeading();
        return s.startsWith("•") || s.startsWith("·") || s.startsWith("-") || s.startsWith("*");
    }
    private static void flush(List<String> bullets, List<String> output, Set<String> terms) {
        bullets.stream().sorted(Comparator.comparingInt((String line) -> score(line, terms)).reversed())
            .forEach(output::add);
        bullets.clear();
    }
    private static int score(String line, Set<String> terms) {
        String lower = line.toLowerCase(Locale.ROOT);
        int score = 0;
        for (String term : terms) if (lower.contains(term)) score++;
        return score;
    }
}
