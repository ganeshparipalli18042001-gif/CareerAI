package com.careerai.resume;

import com.careerai.resume.ResumeDtos.ExportRequest;
import com.careerai.resume.ResumeDtos.UploadResponse;
import com.fasterxml.jackson.databind.JsonNode;
import jakarta.validation.Valid;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.springframework.http.*;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.ByteArrayOutputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/resumes")
public class ResumeController {
    private final ResumeService service;
    public ResumeController(ResumeService service) { this.service = service; }

    @PostMapping(value = "/upload", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public UploadResponse upload(@RequestPart("file") MultipartFile file,
                                 @AuthenticationPrincipal String userId) {
        return service.upload(file, UUID.fromString(userId));
    }

    @GetMapping("/primary")
    public UploadResponse primary(@AuthenticationPrincipal String userId) {
        return service.getPrimary(UUID.fromString(userId));
    }

    @GetMapping("/primary/file")
    public ResponseEntity<byte[]> primaryFile(@AuthenticationPrincipal String userId) {
        PrimaryResume resume = service.getPrimaryFile(UUID.fromString(userId));
        return ResponseEntity.ok()
            .contentType(MediaType.parseMediaType(resume.getContentType()))
            .header(HttpHeaders.CONTENT_DISPOSITION,
                ContentDisposition.attachment().filename(resume.getOriginalFileName()).build().toString())
            .body(resume.getOriginalFile());
    }

    @DeleteMapping("/primary")
    public ResponseEntity<Void> deletePrimary(@AuthenticationPrincipal String userId) {
        service.deletePrimary(UUID.fromString(userId));
        return ResponseEntity.noContent().build();
    }

    @PostMapping(value = "/export", produces = MediaType.APPLICATION_PDF_VALUE)
    public ResponseEntity<byte[]> export(@Valid @RequestBody ExportRequest request) {
        try (PDDocument document = new PDDocument(); ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            PDPage page = new PDPage(PDRectangle.A4);
            document.addPage(page);
            PDType1Font regular = new PDType1Font(Standard14Fonts.FontName.HELVETICA);
            PDType1Font bold = new PDType1Font(Standard14Fonts.FontName.HELVETICA_BOLD);
            float y = page.getMediaBox().getHeight() - 52;
            try (PDPageContentStream stream = new PDPageContentStream(document, page)) {
                List<String> lines = new ArrayList<>();
                flatten(request.content(), lines, "");
                for (int i = 0; i < lines.size(); i++) {
                    String safe = lines.get(i).replaceAll("[^\\x20-\\x7E]", " ").trim();
                    if (safe.isBlank()) continue;
                    if (y < 55) break;
                    stream.beginText();
                    stream.setFont(i == 0 ? bold : regular, i == 0 ? 18 : 9);
                    stream.newLineAtOffset(48, y);
                    stream.showText(safe.substring(0, Math.min(safe.length(), 110)));
                    stream.endText();
                    y -= i == 0 ? 28 : 15;
                }
            }
            document.save(output);
            return ResponseEntity.ok().contentType(MediaType.APPLICATION_PDF)
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=careerai-resume.pdf")
                .body(output.toByteArray());
        } catch (Exception ex) {
            throw new IllegalStateException("PDF export failed", ex);
        }
    }

    private static void flatten(JsonNode node, List<String> lines, String key) {
        if (node == null || node.isNull() || node.isMissingNode()) return;
        if (node.isValueNode()) {
            String value = node.asText("").trim();
            if (!value.isBlank() && !key.equals("rawText")) lines.add(key.isBlank() ? value : key + ": " + value);
        } else if (node.isArray()) node.forEach(item -> flatten(item, lines, ""));
        else if (node.isObject()) node.fields().forEachRemaining(entry -> {
            if (!entry.getKey().equals("rawText")) flatten(entry.getValue(), lines, entry.getKey());
        });
    }
}
