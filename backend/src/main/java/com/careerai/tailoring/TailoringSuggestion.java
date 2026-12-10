package com.careerai.tailoring;
import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;
@Entity @Table(name="resume_tailoring_suggestions")
public class TailoringSuggestion {
 @Id private UUID id;
 @Column(name="session_id",nullable=false) private UUID sessionId;
 @Column(name="target_path",nullable=false,length=160) private String targetPath;
 @Column(nullable=false,length=60) private String section;
 @Column(name="original_text",nullable=false,columnDefinition="text") private String originalText;
 @Column(name="suggested_text",nullable=false,columnDefinition="text") private String suggestedText;
 @Column(nullable=false,columnDefinition="text") private String rationale;
 @Column(nullable=false,columnDefinition="text") private String evidence;
 @Column(nullable=false,length=20) private String status;
 @Column(name="created_at",nullable=false) private Instant createdAt;
 @Column(name="updated_at",nullable=false) private Instant updatedAt;
 protected TailoringSuggestion(){}
 public TailoringSuggestion(UUID sessionId,String targetPath,String section,String originalText,String suggestedText,String rationale,String evidence){
  this.id=UUID.randomUUID();this.sessionId=sessionId;this.targetPath=targetPath;this.section=section;
  this.originalText=originalText;this.suggestedText=suggestedText;this.rationale=rationale;this.evidence=evidence;
  this.status="PENDING";this.createdAt=Instant.now();this.updatedAt=this.createdAt;
 }
 public void updateStatus(String status){this.status=status;this.updatedAt=Instant.now();}
 public UUID getId(){return id;} public UUID getSessionId(){return sessionId;} public String getTargetPath(){return targetPath;}
 public String getSection(){return section;} public String getOriginalText(){return originalText;}
 public String getSuggestedText(){return suggestedText;} public String getRationale(){return rationale;}
 public String getEvidence(){return evidence;} public String getStatus(){return status;} public Instant getCreatedAt(){return createdAt;}
}