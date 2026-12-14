package com.careerai.resume;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.UUID;

public interface PrimaryResumeRepository extends JpaRepository<PrimaryResume, UUID> {}
