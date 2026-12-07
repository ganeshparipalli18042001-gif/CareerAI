package com.careerai.resume;

import com.careerai.resume.ResumeDtos.*;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.apache.tika.Tika;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;
import java.io.IOException;
import java.util.*;

@Service
public class ResumeService {
    private static final long MAX_BYTES = 5L * 1024 * 1024;
    private final ResumeRepository repository;
    private final ObjectMapper mapper;
    private final Tika tika = new Tika();
    public ResumeService(ResumeRepository repository, ObjectMapper mapper) { this.repository=repository; this.mapper=mapper; }

    public List<ResumeResponse> list(UUID userId) { return repository.findAllByUserIdOrderByUpdatedAtDesc(userId).stream().map(this::toResponse).toList(); }
    public ResumeResponse get(UUID userId, UUID id) { return toResponse(owned(userId,id)); }
    public ResumeResponse create(UUID userId, SaveRequest request) {
        JsonNode content = request.content()==null ? emptyContent() : request.content();
        return toResponse(repository.save(new Resume(userId, request.title().trim(), write(content), null)));
    }
    public ResumeResponse update(UUID userId, UUID id, SaveRequest request) {
        Resume resume=owned(userId,id); resume.update(request.title().trim(), write(request.content()==null?emptyContent():request.content()));
        return toResponse(repository.save(resume));
    }
    public void delete(UUID userId, UUID id) { repository.delete(owned(userId,id)); }

    public UploadResponse upload(UUID userId, MultipartFile file) {
        if (file==null || file.isEmpty()) throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Choose a PDF or DOCX file");
        if (file.getSize()>MAX_BYTES) throw new ResponseStatusException(HttpStatus.PAYLOAD_TOO_LARGE,"Maximum upload size is 5 MB");
        String name=Objects.requireNonNullElse(file.getOriginalFilename(), "resume");
        String lower=name.toLowerCase(Locale.ROOT);
        if (!(lower.endsWith(".pdf") || lower.endsWith(".docx"))) throw new ResponseStatusException(HttpStatus.UNSUPPORTED_MEDIA_TYPE,"Only PDF and DOCX files are supported");
        try {
            String detected=tika.detect(file.getInputStream());
            if (lower.endsWith(".pdf") && !detected.equals("application/pdf")) throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"File content is not a valid PDF");
            if (lower.endsWith(".docx") && !detected.contains("officedocument.wordprocessingml.document")) throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"File content is not a valid DOCX");
            String text=tika.parseToString(file.getInputStream());
            JsonNode content=seedFromText(text);
            String title=name.replaceFirst("(?i)\\.(pdf|docx)$", "");
            Resume saved=repository.save(new Resume(userId,title,write(content),name));
            return new UploadResponse(toResponse(saved), text);
        } catch (ResponseStatusException e) { throw e; }
        catch (Exception e) { throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Could not parse this document. Try another PDF or DOCX."); }
    }
    private Resume owned(UUID userId, UUID id) { return repository.findByIdAndUserId(id,userId).orElseThrow(()->new ResponseStatusException(HttpStatus.NOT_FOUND,"Resume not found")); }
    private String write(JsonNode node) { try{return mapper.writeValueAsString(node);}catch(Exception e){throw new IllegalStateException(e);} }
    private ResumeResponse toResponse(Resume r) { try{return new ResumeResponse(r.getId(),r.getTitle(),mapper.readTree(r.getContentJson()),r.getSourceFileName(),r.getCreatedAt(),r.getUpdatedAt());}catch(Exception e){throw new IllegalStateException(e);} }
    private JsonNode emptyContent() {
        var root=mapper.createObjectNode(); root.put("fullName",""); root.put("email",""); root.put("phone",""); root.put("location",""); root.put("summary","");
        root.set("skills",mapper.createArrayNode()); root.set("experience",mapper.createArrayNode()); root.set("education",mapper.createArrayNode()); root.set("projects",mapper.createArrayNode()); return root;
    }
    private JsonNode seedFromText(String text) {
        var root=mapper.createObjectNode(); root.put("fullName",""); root.put("email",first(text,"[A-Z0-9._%+-]+@[A-Z0-9.-]+\\.[A-Z]{2,}"));
        root.put("phone",first(text,"(?<!\\d)(?:\\+?91[- ]?)?[6-9]\\d{9}(?!\\d)")); root.put("location",""); root.put("summary","");
        root.put("rawText",text.length()>20000?text.substring(0,20000):text);
        var skills=mapper.createArrayNode(); for(String skill:List.of("Java","Spring Boot","Microservices","REST API","PostgreSQL","Kafka","React","Python","AWS","Docker")) if(text.toLowerCase(Locale.ROOT).contains(skill.toLowerCase(Locale.ROOT))) skills.add(skill);
        root.set("skills",skills); root.set("experience",mapper.createArrayNode()); root.set("education",mapper.createArrayNode()); root.set("projects",mapper.createArrayNode()); return root;
    }
    private String first(String text,String regex) { var m=java.util.regex.Pattern.compile(regex,java.util.regex.Pattern.CASE_INSENSITIVE).matcher(text); return m.find()?m.group():""; }
}
