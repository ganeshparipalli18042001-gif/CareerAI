package com.careerai.resume;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "primary_resumes")
public class PrimaryResume {
    @Id
    @Column(name = "user_id", nullable = false)
    private UUID userId;

    @Column(name = "title", nullable = false, length = 160)
    private String title;

    @Column(name = "original_file_name", nullable = false, length = 255)
    private String originalFileName;

    @Column(name = "content_type", nullable = false, length = 150)
    private String contentType;

    @Column(name = "original_file", nullable = false, columnDefinition = "bytea")
    private byte[] originalFile;

    @Column(name = "parsed_text", nullable = false, columnDefinition = "text")
    private String parsedText;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected PrimaryResume() {}

    public PrimaryResume(UUID userId, String title, String originalFileName,
                         String contentType, byte[] originalFile, String parsedText) {
        this.userId = userId;
        this.title = title;
        this.originalFileName = originalFileName;
        this.contentType = contentType;
        this.originalFile = originalFile.clone();
        this.parsedText = parsedText;
        this.updatedAt = Instant.now();
    }

    public UUID getUserId() { return userId; }
    public String getTitle() { return title; }
    public String getOriginalFileName() { return originalFileName; }
    public String getContentType() { return contentType; }
    public byte[] getOriginalFile() { return originalFile.clone(); }
    public String getParsedText() { return parsedText; }
    public Instant getUpdatedAt() { return updatedAt; }
}
