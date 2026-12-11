import pytest

from app.ats.analyzer import analyze_resume, extract_skills


def test_skill_matching_recognizes_aliases_without_partial_word_matches():
    skills = extract_skills(
        "JavaScript developer using Java, SpringBoot, PostgreSQL and RESTful services."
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
