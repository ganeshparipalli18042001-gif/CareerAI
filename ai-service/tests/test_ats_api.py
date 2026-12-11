from io import BytesIO

from docx import Document
from fastapi.testclient import TestClient

from app.main import app

client = TestClient(app)


def _docx_bytes() -> bytes:
    document = Document()
    document.add_heading("Professional Summary", level=1)
    document.add_paragraph("Java backend developer with Spring Boot and PostgreSQL experience.")
    output = BytesIO()
    document.save(output)
    return output.getvalue()


def test_health_endpoint_reports_ai_service():
    response = client.get("/health")

    assert response.status_code == 200
    assert response.json()["status"] == "ok"
    assert response.json()["service"] == "careerai-ai"


def test_ats_endpoint_returns_score_skills_and_recommendations():
    response = client.post(
        "/api/v1/ats/analyze",
        json={
            "resumeText": (
                "Professional Summary\nJava backend engineer. Skills: Java, Spring Boot, "
                "REST APIs, PostgreSQL. Experience\nBuilt REST APIs for banking applications."
            ),
            "jobDescription": (
                "We need a Java developer with Spring Boot, Microservices, Kafka, PostgreSQL "
                "and Docker experience. Build scalable REST APIs and work with cloud deployment."
            ),
        },
    )

    assert response.status_code == 200
    result = response.json()
    assert 0 <= result["overallScore"] <= 100
    assert "Java" in result["matchedSkills"]
    assert "Microservices" in result["missingSkills"]
    assert isinstance(result["recommendations"], list)
    assert result["methodology"]
    assert result["disclaimer"]


def test_ats_endpoint_rejects_short_inputs():
    response = client.post(
        "/api/v1/ats/analyze",
        json={"resumeText": "too short", "jobDescription": "short"},
    )

    assert response.status_code == 422


def test_document_parse_endpoint_extracts_docx_text():
    response = client.post(
        "/api/v1/documents/parse",
        files={
            "file": (
                "resume.docx",
                _docx_bytes(),
                "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
            )
        },
    )

    assert response.status_code == 200
    result = response.json()
    assert "Java backend developer" in result["extractedText"]
    assert result["parser"] == "local"
    assert result["characters"] > 0


def test_document_parse_endpoint_rejects_unsupported_file_type():
    response = client.post(
        "/api/v1/documents/parse",
        files={"file": ("resume.txt", b"plain text", "text/plain")},
    )

    assert response.status_code == 400
