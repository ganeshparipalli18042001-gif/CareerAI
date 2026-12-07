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
        "Professional Summary\nJava backend engineer. Skills: Java, Spring Boot, REST APIs, "
        "PostgreSQL. Experience\nBuilt REST APIs for banking applications."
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
