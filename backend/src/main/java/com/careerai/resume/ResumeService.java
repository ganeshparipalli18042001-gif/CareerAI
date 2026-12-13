package com.careerai.resume;

import com.careerai.resume.ResumeDtos.UploadResponse;
import org.apache.tika.Tika;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.util.Locale;
import java.util.Objects;

@Service
public class ResumeService {
    private static final long MAX_BYTES = 5L * 1024 * 1024;
    private final Tika tika = new Tika();

    public UploadResponse upload(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Choose a PDF or DOCX file");
        }
        if (file.getSize() > MAX_BYTES) {
            throw new ResponseStatusException(HttpStatus.PAYLOAD_TOO_LARGE, "Maximum upload size is 5 MB");
        }
        String name = Objects.requireNonNullElse(file.getOriginalFilename(), "resume");
        String lower = name.toLowerCase(Locale.ROOT);
        if (!(lower.endsWith(".pdf") || lower.endsWith(".docx"))) {
            throw new ResponseStatusException(HttpStatus.UNSUPPORTED_MEDIA_TYPE, "Only PDF and DOCX files are supported");
        }
        try {
            String detected = tika.detect(file.getInputStream());
            if (lower.endsWith(".pdf") && !detected.equals("application/pdf")) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "File content is not a valid PDF");
            }
            if (lower.endsWith(".docx") && !detected.contains("officedocument.wordprocessingml.document")) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "File content is not a valid DOCX");
            }
            String extracted = tika.parseToString(file.getInputStream());
            if (extracted.length() > 30000) extracted = extracted.substring(0, 30000);
            return new UploadResponse(name, extracted);
        } catch (ResponseStatusException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                "Could not parse this document. Try another PDF or DOCX.");
        }
    }
}
