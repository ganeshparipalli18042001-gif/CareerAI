package com.careerai.tailoring;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "resume_tailoring_sessions")
public class TailoringSession {
    @Id private UUID id;
    @Column(name = "user_id", nullable = false) private UUID userId;
    @Column(name = "resume_id", nullable = false) private UUID resumeId;
    @Column(name = "job_title", nullable = false, length = 200) private String jobTitle;
    @Column(name = "job_description", nullable = false, columnDefinition = "text") private String jobDescription;
    @Column(nullable = false, length = 40) private String provider;
    @Column(nullable = false, length = 100) private String model;
    @Column(nullable = false, length = 20) private String status;
    @Column(name = "created_at", nullable = false) private Instant createdAt;
    @Column(name = "updated_at", nullable = false) private Instant updatedAt;
    protected TailoringSession() {}
    public TailoringSession(UUID userId, UUID resumeId, String jobTitle, String jobDescription, String provider, String model) {
        this.id = UUID.randomUUID(); this.userId = userId; this.resumeId = resumeId;
        this.jobTitle = jobTitle; this.jobDescription = jobDescription; this.provider = provider;
        this.model = model; this.status = "GENERATED"; this.createdAt = Instant.now(); this.updatedAt = this.createdAt;
    }
    public void markApplied() { this.status = "APPLIED"; this.updatedAt = Instant.now(); }
    public UUID getId(){return id;} public UUID getUserId(){return userId;} public UUID getResumeId(){return resumeId;}
    public String getJobTitle(){return jobTitle;} public String getJobDescription(){return jobDescription;}
    public String getProvider(){return provider;} public String getModel(){return model;} public String getStatus(){return status;}
    public Instant getCreatedAt(){return createdAt;} public Instant getUpdatedAt(){return updatedAt;}
}
