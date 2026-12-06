package com.careerai.profile;
import com.careerai.user.*;import jakarta.validation.Valid;import jakarta.validation.constraints.*;
import org.springframework.http.*;import org.springframework.web.bind.annotation.*;import java.util.*;
@RestController @RequestMapping("/api/v1")
public class ProfileController {
 private final UserRepository users;private final ProfileRepository profiles;
 public ProfileController(UserRepository u,ProfileRepository p){users=u;profiles=p;}
 public record ProfileRequest(String phone,String city,@NotBlank String targetRole,@DecimalMin("0.0") @DecimalMax("50.0") double experienceYears,List<String> skills){}
 public record ProfileResponse(String fullName,String email,String phone,String city,String targetRole,double experienceYears,List<String> skills){}
 @GetMapping("/users/me") public Map<String,String> me(@org.springframework.security.core.annotation.AuthenticationPrincipal String id){var u=users.findById(UUID.fromString(id)).orElseThrow();return Map.of("id",id,"fullName",u.getFullName(),"email",u.getEmail());}
 @GetMapping("/profile") public ProfileResponse get(@org.springframework.security.core.annotation.AuthenticationPrincipal String id){var u=users.findById(UUID.fromString(id)).orElseThrow();var p=profiles.findByUserId(u.getId()).orElseThrow();return dto(u,p);}
 @PutMapping("/profile") public ProfileResponse update(@org.springframework.security.core.annotation.AuthenticationPrincipal String id,@Valid @RequestBody ProfileRequest r){var u=users.findById(UUID.fromString(id)).orElseThrow();var p=profiles.findByUserId(u.getId()).orElseThrow();p.update(r.phone(),r.city(),r.targetRole(),r.experienceYears(),r.skills());profiles.save(p);return dto(u,p);}
 private ProfileResponse dto(AppUser u,UserProfile p){return new ProfileResponse(u.getFullName(),u.getEmail(),p.getPhone(),p.getCity(),p.getTargetRole(),p.getExperienceYears(),p.getSkills());}
}
