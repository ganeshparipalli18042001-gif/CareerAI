package com.careerai.ats;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "ats_recommendations")
public class AtsRecommendation {
    @Id private UUID id;
    @Column(name = "analysis_id", nullable = false) private UUID analysisId;
    @Column(nullable = false, length = 50) private String category;
    @Column(nullable = false, columnDefinition = "text") private String recommendation;
    @Column(name = "source_evidence", columnDefinition = "text") private String sourceEvidence;
    @Column(nullable = false, length = 20) private String status;
    @Column(name = "created_at", nullable = false) private Instant createdAt;

    protected AtsRecommendation() {}

    public AtsRecommendation(UUID analysisId, String category, String recommendation, String sourceEvidence) {
        this.id = UUID.randomUUID();
        this.analysisId = analysisId;
        this.category = category;
        this.recommendation = recommendation;
        this.sourceEvidence = sourceEvidence;
        this.status = "PENDING";
        this.createdAt = Instant.now();
    }

    public void updateStatus(String status) { this.status = status; }
    public UUID getId() { return id; }
    public UUID getAnalysisId() { return analysisId; }
    public String getCategory() { return category; }
    public String getRecommendation() { return recommendation; }
    public String getSourceEvidence() { return sourceEvidence; }
    public String getStatus() { return status; }
    public Instant getCreatedAt() { return createdAt; }
}
