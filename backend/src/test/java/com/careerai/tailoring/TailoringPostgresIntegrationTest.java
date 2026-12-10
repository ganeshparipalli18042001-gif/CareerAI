package com.careerai.tailoring;

import com.careerai.resume.Resume;
import com.careerai.resume.ResumeRepository;
import com.careerai.user.AppUser;
import com.careerai.user.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

@Testcontainers
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE)
class TailoringPostgresIntegrationTest {
    @Container
    static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:16-alpine")
        .withDatabaseName("careerai_test")
        .withUsername("careerai")
        .withPassword("careerai_test_password");

    @DynamicPropertySource
    static void configurePostgres(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", POSTGRES::getUsername);
        registry.add("spring.datasource.password", POSTGRES::getPassword);
        registry.add("spring.jpa.hibernate.ddl-auto", () -> "validate");
        registry.add("spring.flyway.enabled", () -> true);
    }

    @Autowired JdbcTemplate jdbcTemplate;
    @Autowired UserRepository userRepository;
    @Autowired ResumeRepository resumeRepository;
    @Autowired TailoringSessionRepository sessionRepository;
    @Autowired TailoringSuggestionRepository suggestionRepository;
    @Autowired PlatformTransactionManager transactionManager;

    @BeforeEach
    void cleanDatabase() {
        jdbcTemplate.execute("""
            TRUNCATE TABLE resume_tailoring_suggestions,
                resume_tailoring_sessions, resumes, app_users CASCADE
            """);
    }

    @Test
    void appliesAllMigrationsIncludingV5AndValidatesJpaSchema() {
        Integer successfulV5 = jdbcTemplate.queryForObject(
            "SELECT COUNT(*) FROM flyway_schema_history WHERE version = '5' AND success = TRUE",
            Integer.class
        );
        Integer tailoringTables = jdbcTemplate.queryForObject("""
            SELECT COUNT(*) FROM information_schema.tables
            WHERE table_schema = current_schema()
              AND table_name IN ('resume_tailoring_sessions', 'resume_tailoring_suggestions')
            """, Integer.class);
        Integer parentResumeColumn = jdbcTemplate.queryForObject("""
            SELECT COUNT(*) FROM information_schema.columns
            WHERE table_schema = current_schema()
              AND table_name = 'resumes' AND column_name = 'parent_resume_id'
            """, Integer.class);

        assertEquals(1, successfulV5);
        assertEquals(2, tailoringTables);
        assertEquals(1, parentResumeColumn);
    }

    @Test
    void persistsTailoringEntitiesAndExecutesOwnerScopedPessimisticLockQuery() {
        AppUser owner = createUser("owner");
        AppUser anotherUser = createUser("another");
        Resume resume = resumeRepository.saveAndFlush(new Resume(
            owner.getId(), "Backend Resume", "{\"summary\":\"Java backend engineer with Spring Boot experience\"}", "resume.pdf"
        ));
        TailoringSession session = sessionRepository.saveAndFlush(new TailoringSession(
            owner.getId(), resume.getId(), "Java Backend Engineer",
            "Java, Spring Boot, PostgreSQL and microservices", "xai", "grok-4.7"
        ));
        TailoringSuggestion suggestion = suggestionRepository.saveAndFlush(new TailoringSuggestion(
            session.getId(), "summary", "summary", "Java backend engineer",
            "Java backend engineer with Spring Boot expertise", "Adds role-specific detail",
            "The job description requires Spring Boot"
        ));

        Optional<TailoringSession> locked = new TransactionTemplate(transactionManager).execute(
            status -> sessionRepository.findByIdAndUserIdForUpdate(session.getId(), owner.getId())
        );

        assertTrue(locked.isPresent());
        assertEquals("GENERATED", locked.orElseThrow().getStatus());
        assertTrue(sessionRepository.findByIdAndUserId(session.getId(), anotherUser.getId()).isEmpty());
        assertEquals(1, suggestionRepository.findAllBySessionIdOrderByCreatedAtAsc(session.getId()).size());
        assertEquals(suggestion.getId(), suggestionRepository
            .findByIdAndSessionId(suggestion.getId(), session.getId()).orElseThrow().getId());
    }

    @Test
    void databaseRejectsInvalidSessionStatusAndCascadesUserDeletion() {
        AppUser owner = createUser("cascade");
        Resume resume = resumeRepository.saveAndFlush(new Resume(
            owner.getId(), "Resume", "{\"summary\":\"Java backend engineer with Spring Boot experience\"}", "resume.pdf"
        ));
        TailoringSession session = sessionRepository.saveAndFlush(new TailoringSession(
            owner.getId(), resume.getId(), "Java Engineer", "Spring Boot", "ollama", "local"
        ));
        suggestionRepository.saveAndFlush(new TailoringSuggestion(
            session.getId(), "summary", "summary", "Old", "New", "Reason", "Evidence"
        ));

        assertThrows(DataIntegrityViolationException.class, () -> jdbcTemplate.update(
            "UPDATE resume_tailoring_sessions SET status = 'INVALID' WHERE id = ?", session.getId()
        ));

        jdbcTemplate.update("DELETE FROM app_users WHERE id = ?", owner.getId());

        assertEquals(0, countRows("resumes"));
        assertEquals(0, countRows("resume_tailoring_sessions"));
        assertEquals(0, countRows("resume_tailoring_suggestions"));
    }

    @Test
    void rollsBackResumeVersionWhenTheEnclosingTransactionFails() {
        AppUser owner = createUser("rollback");
        int before = countRows("resumes");

        assertThrows(IllegalStateException.class, () -> new TransactionTemplate(transactionManager)
            .executeWithoutResult(status -> {
                resumeRepository.saveAndFlush(new Resume(
                    owner.getId(), "Rolled back version",
                    "{\"summary\":\"Java backend engineer with Spring Boot experience\"}",
                    "resume.pdf"
                ));
                throw new IllegalStateException("Simulated failure after persistence");
            }));

        assertEquals(before, countRows("resumes"));
    }

    private AppUser createUser(String suffix) {
        return userRepository.saveAndFlush(new AppUser(
            "Integration Test " + suffix,
            suffix + "-" + UUID.randomUUID() + "@example.test",
            "not-a-real-password-hash"
        ));
    }

    private int countRows(String table) {
        return jdbcTemplate.queryForObject("SELECT COUNT(*) FROM " + table, Integer.class);
    }
}
