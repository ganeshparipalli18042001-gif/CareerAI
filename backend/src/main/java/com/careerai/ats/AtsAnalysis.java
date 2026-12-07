package com.careerai.ats;

import com.fasterxml.jackson.databind.JsonNode;
import jakarta.persistence.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import java.time.Instant;
import java.math.BigDecimal;
import java.util.UUID;

@Entity
@Table(name = "ats_analyses")
public class AtsAnalysis {
    @Id private UUID id;
    @Column(name = "user_id", nullable = false) private UUID userId;
    @Column(name = "resume_id", nullable = false) private UUID resumeId;
    @Column(name = "job_description_id", nullable = false) private UUID jobDescriptionId;
    @Column(name = "overall_score", nullable = false, precision = 5, scale = 2) private BigDecimal overallScore;
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "analysis_result", nullable = false, columnDefinition = "jsonb")
    private JsonNode analysisResult;
    @Column(name = "created_at", nullable = false) private Instant createdAt;

    protected AtsAnalysis() {}

    public AtsAnalysis(UUID userId, UUID resumeId, UUID jobDescriptionId, double overallScore, JsonNode analysisResult) {
        this.id = UUID.randomUUID();
        this.userId = userId;
        this.resumeId = resumeId;
        this.jobDescriptionId = jobDescriptionId;
        this.overallScore = BigDecimal.valueOf(overallScore).setScale(2, java.math.RoundingMode.HALF_UP);
        this.analysisResult = analysisResult;
        this.createdAt = Instant.now();
    }

    public UUID getId() { return id; }
    public UUID getUserId() { return userId; }
    public UUID getResumeId() { return resumeId; }
    public UUID getJobDescriptionId() { return jobDescriptionId; }
    public BigDecimal getOverallScore() { return overallScore; }
    public JsonNode getAnalysisResult() { return analysisResult; }
    public Instant getCreatedAt() { return createdAt; }
}
