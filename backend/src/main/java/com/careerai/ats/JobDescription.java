package com.careerai.ats;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "job_descriptions")
public class JobDescription {
    @Id private UUID id;
    @Column(name = "user_id", nullable = false) private UUID userId;
    @Column(nullable = false, length = 200) private String title;
    @Column(name = "company_name", length = 200) private String companyName;
    @Column(nullable = false, columnDefinition = "text") private String description;
    @Column(name = "created_at", nullable = false) private Instant createdAt;
    @Column(name = "updated_at", nullable = false) private Instant updatedAt;

    protected JobDescription() {}

    public JobDescription(UUID userId, String title, String companyName, String description) {
        this.id = UUID.randomUUID();
        this.userId = userId;
        this.title = title;
        this.companyName = companyName;
        this.description = description;
        this.createdAt = Instant.now();
        this.updatedAt = this.createdAt;
    }

    public UUID getId() { return id; }
    public UUID getUserId() { return userId; }
    public String getTitle() { return title; }
    public String getCompanyName() { return companyName; }
    public String getDescription() { return description; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
}
