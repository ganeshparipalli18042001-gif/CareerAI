package com.careerai.tailoring;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.*;
public interface TailoringSuggestionRepository extends JpaRepository<TailoringSuggestion,UUID>{
 List<TailoringSuggestion> findAllBySessionIdOrderByCreatedAtAsc(UUID sessionId);
 Optional<TailoringSuggestion> findByIdAndSessionId(UUID id,UUID sessionId);
}