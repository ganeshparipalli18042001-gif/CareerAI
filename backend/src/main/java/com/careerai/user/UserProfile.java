package com.careerai.user;
import jakarta.persistence.*;
import java.time.Instant;
import java.util.*;
@Entity @Table(name="user_profiles")
public class UserProfile {
 @Id private UUID id;
 @OneToOne(fetch=FetchType.LAZY) @JoinColumn(name="user_id", nullable=false, unique=true) private AppUser user;
 private String phone; private String city;
 @Column(name="target_role", nullable=false) private String targetRole="Java Backend Developer";
 @Column(name="experience_years", nullable=false) private double experienceYears=2.0;
 @Column(name="skills", columnDefinition="text[]") private String[] skills = new String[0];
 @Column(name="updated_at") private Instant updatedAt=Instant.now();
 protected UserProfile() {}
 public UserProfile(AppUser user){this.id=UUID.randomUUID();this.user=user;}
 public void update(String phone,String city,String role,double years,List<String> skills){this.phone=phone;this.city=city;this.targetRole=role;this.experienceYears=years;this.skills=skills==null?new String[0]:skills.toArray(String[]::new);this.updatedAt=Instant.now();}
 public String getPhone(){return phone;} public String getCity(){return city;} public String getTargetRole(){return targetRole;} public double getExperienceYears(){return experienceYears;} public List<String> getSkills(){return Arrays.asList(skills==null?new String[0]:skills);}
}
