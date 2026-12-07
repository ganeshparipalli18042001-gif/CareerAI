"""Explainable, deterministic resume-to-job-description comparison."""
from __future__ import annotations

import re
from collections import Counter

SKILL_ALIASES = {
    "Java": ["java"],
    "Spring Boot": ["spring boot", "springboot"],
    "Spring Framework": ["spring framework"],
    "Microservices": ["microservices", "microservice"],
    "REST APIs": ["rest api", "rest apis", "restful api", "restful services"],
    "SQL": ["sql"],
    "PostgreSQL": ["postgresql", "postgres"],
    "MySQL": ["mysql"],
    "Hibernate": ["hibernate"],
    "JPA": ["jpa", "java persistence api"],
    "Kafka": ["kafka", "apache kafka"],
    "RabbitMQ": ["rabbitmq", "rabbit mq"],
    "Redis": ["redis"],
    "Docker": ["docker"],
    "Kubernetes": ["kubernetes", "k8s"],
    "AWS": ["aws", "amazon web services"],
    "Microsoft Azure": ["azure"],
    "Google Cloud": ["gcp", "google cloud platform"],
    "Jenkins": ["jenkins"],
    "CI/CD": ["ci/cd", "continuous integration", "continuous delivery"],
    "Git": ["git", "github", "gitlab"],
    "Maven": ["maven"],
    "Gradle": ["gradle"],
    "React": ["react", "react.js", "reactjs"],
    "JavaScript": ["javascript"],
    "TypeScript": ["typescript"],
    "Python": ["python"],
    "FastAPI": ["fastapi"],
    "LangChain": ["langchain"],
    "LangGraph": ["langgraph"],
    "Spring AI": ["spring ai"],
    "JUnit": ["junit"],
    "Mockito": ["mockito"],
    "OAuth2": ["oauth2", "oauth 2.0"],
    "JWT": ["jwt", "json web token"],
    "System Design": ["system design", "high level design", "low level design", "hld", "lld"],
    "Data Structures and Algorithms": ["data structures", "algorithms", "dsa"],
    "Multithreading": ["multithreading", "multi threading", "concurrency"],
    "GraphQL": ["graphql"],
    "MongoDB": ["mongodb", "mongo db"],
    "Elasticsearch": ["elasticsearch"],
    "Terraform": ["terraform"],
    "Helm": ["helm"],
}

STOP_WORDS = {
    "and", "the", "for", "with", "you", "your", "our", "are", "will", "can",
    "have", "has", "had", "from", "this", "that", "their", "they", "them",
    "who", "what", "when", "where", "why", "how", "into", "onto", "over",
    "under", "within", "across", "about", "role", "team", "work", "working",
    "years", "year", "experience", "strong", "good", "excellent", "ability",
    "required", "preferred", "must", "should", "responsibilities", "responsible",
    "requirements", "requirement", "skills", "skill", "knowledge", "including",
    "such", "etc", "using", "used", "use", "build", "develop", "design",
    "support", "ensure", "including", "plus", "least", "more", "than", "not",
    "job", "description", "candidate", "ideal", "looking", "seeking",
}

def _contains(text: str, phrase: str) -> bool:
    pattern = r"(?<![A-Za-z0-9+#])" + re.escape(phrase.lower()) + r"(?![A-Za-z0-9+#])"
    return re.search(pattern, text.lower()) is not None

def extract_skills(text: str) -> list[str]:
    return [
        skill for skill, aliases in SKILL_ALIASES.items()
        if any(_contains(text, alias) for alias in aliases)
    ]

def extract_keywords(text: str, limit: int = 40) -> list[str]:
    words = re.findall(r"[a-zA-Z][a-zA-Z0-9+#.-]{2,}", text.lower())
    counts = Counter(w.strip(".-") for w in words if w not in STOP_WORDS and len(w) > 2)
    return [word for word, _ in counts.most_common(limit)]

def analyze_resume(resume_text: str, job_description: str) -> dict:
    resume_text = (resume_text or "").strip()
    job_description = (job_description or "").strip()
    if len(resume_text) < 30:
        raise ValueError("Resume text is too short. Save a resume with meaningful text before analysis.")
    if len(job_description) < 80:
        raise ValueError("Please provide a job description with at least 80 characters.")

    resume_skills = extract_skills(resume_text)
    job_skills = extract_skills(job_description)
    matched_skills = [s for s in job_skills if s in resume_skills]
    missing_skills = [s for s in job_skills if s not in resume_skills]

    job_keywords = extract_keywords(job_description, 40)
    resume_lower = resume_text.lower()
    matched_keywords = [w for w in job_keywords if _contains(resume_lower, w)]
    missing_keywords = [w for w in job_keywords if w not in matched_keywords]

    if job_skills:
        skill_score = len(matched_skills) / len(job_skills) * 70
        keyword_score = (len(matched_keywords) / max(1, len(job_keywords))) * 30
        overall = skill_score + keyword_score
    else:
        skill_score = 0.0
        keyword_score = (len(matched_keywords) / max(1, len(job_keywords))) * 100
        overall = keyword_score

    recommendations = []
    for skill in missing_skills[:12]:
        recommendations.append({
            "category": "MISSING_SKILL",
            "recommendation": f"The job description mentions {skill}, but it was not detected in the resume. Add it only if you have genuine hands-on experience.",
            "sourceEvidence": f"Job description skill: {skill}",
        })

    for keyword in missing_keywords[:8]:
        recommendations.append({
            "category": "MISSING_KEYWORD",
            "recommendation": f"Review whether '{keyword}' accurately describes your work. If relevant, include it naturally in the appropriate resume section.",
            "sourceEvidence": f"Keyword found in job description: {keyword}",
        })

    lower_resume = resume_lower
    for section, aliases, message in [
        ("SUMMARY", ["summary", "professional summary", "profile"], "Consider adding a concise professional summary aligned to this role, using only verified experience."),
        ("EXPERIENCE", ["experience", "employment", "work history"], "Add or improve your work-experience section with factual responsibilities and outcomes."),
        ("PROJECTS", ["projects", "project experience"], "Add relevant projects only when you have actually completed them."),
        ("EDUCATION", ["education", "b.tech", "bachelor", "degree"], "Make your education details easy to identify."),
    ]:
        if not any(a in lower_resume for a in aliases):
            recommendations.append({
                "category": f"SECTION_{section}",
                "recommendation": message,
                "sourceEvidence": f"No clear {section.lower()} section heading was detected in the extracted resume text.",
            })

    return {
        "overallScore": round(max(0.0, min(100.0, overall)), 2),
        "scoreBreakdown": {
            "skillCoverage": round((len(matched_skills) / len(job_skills) * 100) if job_skills else 0.0, 2),
            "keywordCoverage": round((len(matched_keywords) / max(1, len(job_keywords)) * 100), 2),
            "skillWeight": 70 if job_skills else 0,
            "keywordWeight": 30 if job_skills else 100,
        },
        "resumeSkills": resume_skills,
        "jobSkills": job_skills,
        "matchedSkills": matched_skills,
        "missingSkills": missing_skills,
        "matchedKeywords": matched_keywords,
        "missingKeywords": missing_keywords,
        "recommendations": recommendations,
        "methodology": "Deterministic heuristic comparison: skill coverage and job-description keyword coverage. This is not an employer ATS score or a hiring prediction.",
        "disclaimer": "Do not add a missing skill, keyword, qualification, metric or achievement unless it accurately reflects your real experience.",
    }
