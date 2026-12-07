"""Local PDF/DOCX text extraction. No external AI or paid API is used."""
from io import BytesIO
from pathlib import Path
from pypdf import PdfReader
from docx import Document

MAX_BYTES = 5 * 1024 * 1024
ALLOWED = {".pdf", ".docx"}


def extract_text(filename: str, data: bytes) -> str:
    suffix = Path(filename).suffix.lower()
    if suffix not in ALLOWED:
        raise ValueError("Only PDF and DOCX files are supported")
    if not data:
        raise ValueError("The uploaded file is empty")
    if len(data) > MAX_BYTES:
        raise ValueError("Maximum upload size is 5 MB")
    if suffix == ".pdf":
        if not data.startswith(b"%PDF"):
            raise ValueError("The uploaded file is not a valid PDF")
        reader = PdfReader(BytesIO(data))
        return "\n".join(page.extract_text() or "" for page in reader.pages).strip()
    if not data.startswith(b"PK"):
        raise ValueError("The uploaded file is not a valid DOCX")
    doc = Document(BytesIO(data))
    paragraphs = [p.text for p in doc.paragraphs if p.text.strip()]
    for table in doc.tables:
        for row in table.rows:
            paragraphs.append(" | ".join(cell.text for cell in row.cells))
    return "\n".join(paragraphs).strip()
