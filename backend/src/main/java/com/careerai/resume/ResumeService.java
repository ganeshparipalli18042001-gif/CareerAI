package com.careerai.resume;

import com.careerai.resume.ResumeDtos.UploadResponse;
import org.apache.tika.exception.TikaException;
import org.apache.tika.metadata.Metadata;
import org.apache.tika.parser.AutoDetectParser;
import org.apache.tika.parser.ParseContext;
import org.apache.tika.sax.BodyContentHandler;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;
import org.xml.sax.SAXException;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.Locale;
import java.util.Objects;

@Service
public class ResumeService {
    private static final long MAX_BYTES = 5L * 1024 * 1024;
    private static final int MAX_TEXT_LENGTH = 30000;
    private static final int MIN_TEXT_LENGTH = 30;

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
            byte[] bytes = file.getBytes();
            AutoDetectParser parser = new AutoDetectParser();
            Metadata metadata = new Metadata();
            BodyContentHandler handler = new BodyContentHandler(-1);
            parser.parse(new ByteArrayInputStream(bytes), handler, metadata, new ParseContext());

            String extracted = normalizeExtractedText(handler.toString());
            if (extracted.length() < MIN_TEXT_LENGTH) {
                throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_ENTITY,
                    "We couldn't extract enough readable text from this file. Please try a text-based PDF or DOCX.");
            }

            if (extracted.length() > MAX_TEXT_LENGTH) {
                extracted = extracted.substring(0, MAX_TEXT_LENGTH);
            }
            return new UploadResponse(name, extracted, extracted.length(), metadata.get("Content-Type"));
        } catch (ResponseStatusException ex) {
            throw ex;
        } catch (IOException | TikaException | SAXException ex) {
            throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_ENTITY,
                "Could not extract text from this document. Please try another PDF or DOCX.");
        } catch (Exception ex) {
            throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_ENTITY,
                "Could not parse this document. It may be damaged, encrypted, or image-only.");
        }
    }

    private static String normalizeExtractedText(String text) {
        return text.replace("\r\n", "\n")
            .replace('\r', '\n')
            .replaceAll("(?<=\\p{L})-\\s*\\n\\s*(?=\\p{L})", "")
            .replaceAll("[\\t\\x0B\\f]+", " ")
            .replaceAll(" *\\n *", "\\n")
            .replaceAll("\\n{3,}", "\\n\\n")
            .trim();
    }
}
