package com.careerai.ats;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface AtsRecommendationRepository extends JpaRepository<AtsRecommendation, UUID> {
    List<AtsRecommendation> findAllByAnalysisIdOrderByCreatedAtAsc(UUID analysisId);
    Optional<AtsRecommendation> findByIdAndAnalysisId(UUID id, UUID analysisId);
}
