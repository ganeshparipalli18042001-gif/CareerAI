import pytest

from app.ats.analyzer import analyze_resume, extract_skills, extract_keywords


def test_extracts_java_backend_skills():
    found = extract_skills("Built Java Spring Boot microservices with PostgreSQL and Kafka.")
    assert "Java" in found
    assert "Spring Boot" in found
    assert "Microservices" in found
    assert "PostgreSQL" in found
    assert "Kafka" in found


def test_does_not_match_java_inside_javascript():
    assert "Java" not in extract_skills("Frontend developer using JavaScript only.")


def test_analyzer_returns_explainable_score_and_gaps():
    resume = (
        "Professional Summary\\nJava backend engineer. Skills: Java, Spring Boot, REST APIs, "
        "PostgreSQL. Experience\\nBuilt REST APIs for banking applications."
    )
    jd = (
        "We need a Java developer with Spring Boot, Microservices, Kafka, PostgreSQL and "
        "Docker experience. Build scalable REST APIs and work with cloud deployment."
    )
    result = analyze_resume(resume, jd)
    assert 0 <= result["overallScore"] <= 100
    assert "Java" in result["matchedSkills"]
    assert "Microservices" in result["missingSkills"]
    assert isinstance(result["recommendations"], list)


def test_rejects_too_short_resume():
    with pytest.raises(ValueError):
        analyze_resume("too short", "This is a sufficiently long job description " * 3)


def test_rejects_short_job_description():
    with pytest.raises(ValueError):
        analyze_resume("A sufficiently long resume " * 10, "short JD")


def test_skill_matching_recognizes_aliases_without_partial_word_matches():
    skills = extract_skills(
        "JavaScript developer using Java, SpringBoot, PostgreSQL and RESTful API services."
    )
    assert "Java" in skills
    assert "Spring Boot" in skills
    assert "PostgreSQL" in skills
    assert "REST APIs" in skills


def test_skill_coverage_uses_recognized_job_skills():
    result = analyze_resume(
        "Professional Summary: Java and Spring Boot developer. Experience building APIs.",
        (
            "We need Java, Spring Boot, Microservices and Kafka experience. "
            "The engineer will build and maintain distributed services."
        ),
    )
    assert result["scoreBreakdown"]["skillCoverage"] == 50.0
    assert result["scoreBreakdown"]["skillWeight"] == 70
    assert set(result["matchedSkills"]) == {"Java", "Spring Boot"}
    assert set(result["missingSkills"]) == {"Microservices", "Kafka"}


def test_keyword_only_job_description_uses_keyword_weight_of_100():
    result = analyze_resume(
        "Experienced specialist in payments operations and customer onboarding.",
        (
            "Seeking a payments specialist for customer onboarding, transaction "
            "reconciliation, operational reporting and process improvement."
        ),
    )
    assert result["jobSkills"] == []
    assert result["scoreBreakdown"]["skillWeight"] == 0
    assert result["scoreBreakdown"]["keywordWeight"] == 100
    assert 0 <= result["overallScore"] <= 100


def test_recommendations_include_evidence_and_truthfulness_guidance():
    result = analyze_resume(
        "Professional Summary: Java developer with Spring Boot experience.",
        (
            "Java developer required with Spring Boot, Microservices, Kafka and "
            "PostgreSQL experience. Build scalable services for financial systems."
        ),
    )
    assert any(
        item["category"] == "MISSING_SKILL"
        and "Microservices" in item["sourceEvidence"]
        for item in result["recommendations"]
    )
    assert "unless it accurately reflects" in result["disclaimer"]


@pytest.mark.parametrize(
    ("resume", "job"),
    [
        ("short", "A" * 100),
        ("A" * 50, "short"),
    ],
)
def test_analyzer_rejects_inputs_below_minimum_lengths(resume, job):
    with pytest.raises(ValueError):
        analyze_resume(resume, job)
