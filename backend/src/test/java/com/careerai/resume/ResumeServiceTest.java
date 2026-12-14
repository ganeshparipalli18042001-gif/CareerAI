package com.careerai.resume;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.mock;

class ResumeServiceTest {
    private final ResumeService service = new ResumeService(mock(PrimaryResumeRepository.class));
    private final UUID userId = UUID.randomUUID();

    @Test
    void rejectsUnsupportedFileTypesBeforePersisting() {
        var file = new MockMultipartFile("file", "resume.txt", "text/plain", "resume text".getBytes());
        ResponseStatusException error = assertThrows(ResponseStatusException.class, () -> service.upload(file, userId));
        assertEquals(415, error.getStatusCode().value());
    }

    @Test
    void rejectsEmptyUpload() {
        var file = new MockMultipartFile("file", "resume.pdf", "application/pdf", new byte[0]);
        ResponseStatusException error = assertThrows(ResponseStatusException.class, () -> service.upload(file, userId));
        assertEquals(400, error.getStatusCode().value());
    }
}
