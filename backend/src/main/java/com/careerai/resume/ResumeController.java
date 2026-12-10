package com.careerai.resume;

import com.careerai.resume.ResumeDtos.*;
import com.fasterxml.jackson.databind.JsonNode;
import jakarta.validation.Valid;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDFont;
import org.apache.pdfbox.pdmodel.font.PDType0Font;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.springframework.http.*;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/resumes")
public class ResumeController {
    private final ResumeService service;
    private final String pdfFontPath;

    public ResumeController(ResumeService service,
                            @org.springframework.beans.factory.annotation.Value("${app.pdf.font-path:}") String pdfFontPath) {
        this.service = service;
        this.pdfFontPath = pdfFontPath;
    }

    @GetMapping
    public java.util.List<ResumeResponse> list(@AuthenticationPrincipal String userId) {
        return service.list(UUID.fromString(userId));
    }

    @PostMapping
    public ResponseEntity<ResumeResponse> create(@AuthenticationPrincipal String userId,
                                                  @Valid @RequestBody SaveRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(service.create(UUID.fromString(userId), request));
    }

    @GetMapping("/{id}")
    public ResumeResponse get(@AuthenticationPrincipal String userId, @PathVariable UUID id) {
        return service.get(UUID.fromString(userId), id);
    }

    @PutMapping("/{id}")
    public ResumeResponse update(@AuthenticationPrincipal String userId, @PathVariable UUID id,
                                 @Valid @RequestBody SaveRequest request) {
        return service.update(UUID.fromString(userId), id, request);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@AuthenticationPrincipal String userId, @PathVariable UUID id) {
        service.delete(UUID.fromString(userId), id);
        return ResponseEntity.noContent().build();
    }

    @PostMapping(value = "/upload", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public UploadResponse upload(@AuthenticationPrincipal String userId, @RequestPart("file") MultipartFile file) {
        return service.upload(UUID.fromString(userId), file);
    }

    @PostMapping(value = "/{id}/export", produces = MediaType.APPLICATION_PDF_VALUE)
    public ResponseEntity<byte[]> export(@AuthenticationPrincipal String userId, @PathVariable UUID id) {
        ResumeResponse resume = service.get(UUID.fromString(userId), id);
        try (PDDocument document = new PDDocument(); ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            ResumePdfWriter writer = new ResumePdfWriter(document, pdfFontPath);
            writer.heading(resume.content().path("fullName").asText(resume.title()), 20);
            writer.line(join(resume.content(), "email", "phone", "location"), 9);
            writer.section("Professional Summary");
            writer.paragraph(resume.content().path("summary").asText(""));
            writer.section("Skills");
            JsonNode skills = resume.content().path("skills");
            if (skills.isArray()) writer.paragraph(String.join("  •  ", iterable(skills)));
            writer.section("Experience");
            for (JsonNode item : array(resume.content(), "experience")) {
                writer.subheading(join(item, "role", "company"));
                writer.line(join(item, "startDate", "endDate"), 9);
                writer.paragraph(item.path("description").asText(""));
            }
            writer.section("Education");
            for (JsonNode item : array(resume.content(), "education")) {
                writer.subheading(join(item, "degree", "institution"));
                writer.line(item.path("year").asText(""), 9);
            }
            writer.section("Projects");
            for (JsonNode item : array(resume.content(), "projects")) {
                writer.subheading(item.path("name").asText("Project"));
                writer.paragraph(item.path("description").asText(""));
            }
            writer.finish();
            document.save(output);
            return ResponseEntity.ok()
                    .contentType(MediaType.APPLICATION_PDF)
                    .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=careerai-resume.pdf")
                    .body(output.toByteArray());
        } catch (Exception exception) {
            throw new IllegalStateException("PDF export failed", exception);
        }
    }

    private static java.util.List<JsonNode> array(JsonNode node, String field) {
        java.util.List<JsonNode> values = new java.util.ArrayList<>();
        JsonNode array = node.path(field);
        if (array.isArray()) array.forEach(values::add);
        return values;
    }

    private static java.util.List<String> iterable(JsonNode node) {
        java.util.List<String> values = new java.util.ArrayList<>();
        node.forEach(value -> values.add(value.asText()));
        return values;
    }

    private static String join(JsonNode node, String... fields) {
        java.util.List<String> values = new java.util.ArrayList<>();
        for (String field : fields) {
            String value = node.path(field).asText("").trim();
            if (!value.isBlank()) values.add(value);
        }
        return String.join(" | ", values);
    }

    private static final class ResumePdfWriter {
        private final PDDocument document;
        private PDPageContentStream stream;
        private float y;
        private static final float LEFT = 48;
        private static final float BOTTOM = 48;
        private static final float WIDTH = 500;
        private final PDFont regular;
        private final PDFont bold;

        private ResumePdfWriter(PDDocument document, String fontPath) throws java.io.IOException {
            this.document = document;
            if (fontPath != null && !fontPath.isBlank()) {
                try (InputStream fontStream = Files.newInputStream(Path.of(fontPath))) {
                    // A Unicode TrueType font (for example Noto Sans Telugu) preserves
                    // non-Latin resume content. The same face is used for bold labels.
                    this.regular = PDType0Font.load(document, fontStream);
                    this.bold = this.regular;
                }
            } else {
                // Standard PDF fonts remain the lightweight default for English-only resumes.
                this.regular = new PDType1Font(Standard14Fonts.FontName.HELVETICA);
                this.bold = new PDType1Font(Standard14Fonts.FontName.HELVETICA_BOLD);
            }
            newPage();
        }

        private void newPage() throws java.io.IOException {
            if (stream != null) stream.close();
            PDPage page = new PDPage(PDRectangle.A4);
            document.addPage(page);
            stream = new PDPageContentStream(document, page);
            y = page.getMediaBox().getHeight() - 52;
        }

        private void ensure(float height) throws java.io.IOException {
            if (y - height < BOTTOM) newPage();
        }

        private void heading(String value, int size) throws java.io.IOException {
            if (value == null || value.isBlank()) return;
            ensure(size + 14);
            write(value, bold, size);
            y -= 12;
        }

        private void section(String value) throws java.io.IOException {
            ensure(28);
            y -= 5;
            write(value.toUpperCase(java.util.Locale.ROOT), bold, 11);
            y -= 5;
        }

        private void subheading(String value) throws java.io.IOException {
            if (value == null || value.isBlank()) return;
            ensure(18);
            write(value, bold, 10);
        }

        private void line(String value, int size) throws java.io.IOException {
            if (value == null || value.isBlank()) return;
            paragraph(value, size);
        }

        private void paragraph(String value) throws java.io.IOException { paragraph(value, 9); }

        private void paragraph(String value, int size) throws java.io.IOException {
            if (value == null || value.isBlank()) return;
            String normalized = value.replace('\n', ' ').replace('\r', ' ');
            StringBuilder line = new StringBuilder();
            for (String word : normalized.split("\\s+")) {
                String candidate = line.isEmpty() ? word : line + " " + word;
                if (regular.getStringWidth(safe(candidate)) / 1000 * size > WIDTH && !line.isEmpty()) {
                    ensure(size + 4);
                    write(line.toString(), regular, size);
                    line.setLength(0);
                    line.append(word);
                } else {
                    line.setLength(0);
                    line.append(candidate);
                }
            }
            if (!line.isEmpty()) {
                ensure(size + 4);
                write(line.toString(), regular, size);
            }
            y -= 4;
        }

        private void write(String value, PDFont font, int size) throws java.io.IOException {
            ensure(size + 3);
            stream.beginText();
            stream.setFont(font, size);
            stream.newLineAtOffset(LEFT, y);
            stream.showText(safe(value));
            stream.endText();
            y -= size + 4;
        }

        private String safe(String value) {
            return value == null ? "" : value;
        }

        private void finish() throws java.io.IOException {
            if (stream != null) stream.close();
        }
    }
}
