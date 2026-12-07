package com.careerai.resume;

import com.careerai.resume.ResumeDtos.SaveRequest;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.web.server.ResponseStatusException;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ResumeServiceTest {
    @Mock ResumeRepository repository;
    private ResumeService service;
    private final ObjectMapper mapper = new ObjectMapper();
    @org.junit.jupiter.api.BeforeEach void setUp() { service = new ResumeService(repository, mapper); }

    @Test void createsResumeForAuthenticatedOwner() throws Exception {
        UUID owner=UUID.randomUUID();
        var body=mapper.readTree("{\"fullName\":\"Ganesh\",\"skills\":[\"Java\"]}");
        when(repository.save(any(Resume.class))).thenAnswer(inv -> inv.getArgument(0));
        var result=service.create(owner,new SaveRequest("Backend Resume",body));
        assertEquals("Backend Resume",result.title());
        assertEquals("Ganesh",result.content().get("fullName").asText());
        verify(repository).save(any(Resume.class));
    }

    @Test void cannotReadAnotherUsersResume() {
        UUID owner=UUID.randomUUID(), other=UUID.randomUUID(), id=UUID.randomUUID();
        when(repository.findByIdAndUserId(id,owner)).thenReturn(Optional.empty());
        assertThrows(ResponseStatusException.class,()->service.get(owner,id));
        verify(repository).findByIdAndUserId(id,owner);
    }
}
