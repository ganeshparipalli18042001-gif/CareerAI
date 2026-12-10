package com.careerai.resume;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "resumes")
public class Resume {
    @Id private UUID id;
    @Column(name = "user_id", nullable = false) private UUID userId;
    @Column(nullable = false, length = 160) private String title;
    @Column(name = "content_json", nullable = false, columnDefinition = "text") private String contentJson;
    @Column(name = "source_file_name") private String sourceFileName;
    @Column(name = "parent_resume_id") private UUID parentResumeId;
    @Column(name = "created_at", nullable = false) private Instant createdAt;
    @Column(name = "updated_at", nullable = false) private Instant updatedAt;

    protected Resume() {}
    public Resume(UUID userId, String title, String contentJson, String sourceFileName) {
        this(userId, title, contentJson, sourceFileName, null);
    }
    public Resume(UUID userId, String title, String contentJson, String sourceFileName, UUID parentResumeId) {
        this.id = UUID.randomUUID(); this.userId = userId; this.title = title;
        this.contentJson = contentJson; this.sourceFileName = sourceFileName;
        this.parentResumeId = parentResumeId;
        this.createdAt = Instant.now(); this.updatedAt = this.createdAt;
    }
    public void update(String title, String contentJson) {
        this.title = title; this.contentJson = contentJson; this.updatedAt = Instant.now();
    }
    public UUID getId(){ return id; } public UUID getUserId(){ return userId; }
    public String getTitle(){ return title; } public String getContentJson(){ return contentJson; }
    public String getSourceFileName(){ return sourceFileName; } public UUID getParentResumeId(){ return parentResumeId; }
    public Instant getCreatedAt(){ return createdAt; } public Instant getUpdatedAt(){ return updatedAt; }
}
