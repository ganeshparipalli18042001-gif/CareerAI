package com.careerai.tailoring;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.*;
public interface TailoringSessionRepository extends JpaRepository<TailoringSession,UUID>{
 List<TailoringSession> findAllByUserIdOrderByCreatedAtDesc(UUID userId);
 Optional<TailoringSession> findByIdAndUserId(UUID id,UUID userId);
}