package com.careerai.tailoring;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.*;

public interface TailoringSessionRepository extends JpaRepository<TailoringSession, UUID> {
    List<TailoringSession> findAllByUserIdOrderByCreatedAtDesc(UUID userId);

    Optional<TailoringSession> findByIdAndUserId(UUID id, UUID userId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select session from TailoringSession session where session.id = :id and session.userId = :userId")
    Optional<TailoringSession> findByIdAndUserIdForUpdate(
        @Param("id") UUID id,
        @Param("userId") UUID userId
    );
}
