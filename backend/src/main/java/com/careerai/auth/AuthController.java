package com.careerai.auth;
import com.careerai.user.*;import com.careerai.security.JwtService;
import jakarta.validation.Valid;import jakarta.validation.constraints.*;
import org.springframework.http.*;import org.springframework.security.crypto.password.PasswordEncoder;import org.springframework.web.bind.annotation.*;import java.util.*;
@RestController @RequestMapping("/api/v1/auth")
public class AuthController {
 private final UserRepository users;private final ProfileRepository profiles;private final PasswordEncoder encoder;private final JwtService jwt;
 public AuthController(UserRepository u,ProfileRepository p,PasswordEncoder e,JwtService j){users=u;profiles=p;encoder=e;jwt=j;}
 public record RegisterRequest(@NotBlank @Size(max=120) String fullName,@Email @NotBlank String email,@Size(min=8,max=72) String password){}
 public record LoginRequest(@Email @NotBlank String email,@NotBlank String password){}
 public record UserDto(String id,String fullName,String email){}
 public record AuthResponse(String token,String tokenType,UserDto user){}
 @PostMapping("/register") public ResponseEntity<?> register(@Valid @RequestBody RegisterRequest r){
  String email=r.email().trim().toLowerCase(Locale.ROOT);if(users.existsByEmailIgnoreCase(email))return ResponseEntity.status(409).body(Map.of("error","Email is already registered"));
  AppUser u=users.save(new AppUser(r.fullName().trim(),email,encoder.encode(r.password())));profiles.save(new UserProfile(u));return ResponseEntity.status(201).body(response(u));
 }
 @PostMapping("/login") public ResponseEntity<?> login(@Valid @RequestBody LoginRequest r){
  var u=users.findByEmailIgnoreCase(r.email().trim()).orElse(null);if(u==null||!encoder.matches(r.password(),u.getPasswordHash()))return ResponseEntity.status(401).body(Map.of("error","Invalid email or password"));return ResponseEntity.ok(response(u));
 }
 private AuthResponse response(AppUser u){return new AuthResponse(jwt.generate(u),"Bearer",new UserDto(u.getId().toString(),u.getFullName(),u.getEmail()));}
}
