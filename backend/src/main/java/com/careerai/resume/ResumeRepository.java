package com.careerai.resume;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.*;
public interface ResumeRepository extends JpaRepository<Resume, UUID> {
    List<Resume> findAllByUserIdOrderByUpdatedAtDesc(UUID userId);
    Optional<Resume> findByIdAndUserId(UUID id, UUID userId);
}
