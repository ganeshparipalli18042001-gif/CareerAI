package com.careerai.ats;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface AtsAnalysisRepository extends JpaRepository<AtsAnalysis, UUID> {
    List<AtsAnalysis> findAllByUserIdOrderByCreatedAtDesc(UUID userId);
    Optional<AtsAnalysis> findByIdAndUserId(UUID id, UUID userId);
}
