package com.careerai.user;
import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;
@Entity @Table(name="app_users")
public class AppUser {
 @Id private UUID id;
 @Column(name="full_name", nullable=false) private String fullName;
 @Column(nullable=false, unique=true) private String email;
 @Column(name="password_hash", nullable=false) private String passwordHash;
 @Column(name="created_at", nullable=false) private Instant createdAt;
 protected AppUser() {}
 public AppUser(String fullName,String email,String passwordHash) { this.id=UUID.randomUUID(); this.fullName=fullName; this.email=email; this.passwordHash=passwordHash; this.createdAt=Instant.now(); }
 public UUID getId(){return id;} public String getFullName(){return fullName;} public String getEmail(){return email;} public String getPasswordHash(){return passwordHash;}
}
