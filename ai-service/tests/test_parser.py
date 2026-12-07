import pytest
from docx import Document
from io import BytesIO
from app.parser import extract_text


def test_rejects_unsupported_extension():
    with pytest.raises(ValueError, match="Only PDF and DOCX"):
        extract_text("resume.txt", b"hello")


def test_rejects_empty_file():
    with pytest.raises(ValueError, match="empty"):
        extract_text("resume.docx", b"")


def test_extracts_docx_text():
    doc = Document()
    doc.add_paragraph("Ganesh Paripalli")
    doc.add_paragraph("Java Spring Boot Developer")
    buf = BytesIO()
    doc.save(buf)
    text = extract_text("resume.docx", buf.getvalue())
    assert "Ganesh Paripalli" in text
    assert "Spring Boot" in text


def test_rejects_fake_pdf():
    with pytest.raises(ValueError, match="valid PDF"):
        extract_text("resume.pdf", b"not a pdf")
