package com.careerai.ats;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.UUID;

public interface JobDescriptionRepository extends JpaRepository<JobDescription, UUID> {}
