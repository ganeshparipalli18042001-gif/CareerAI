package com.careerai.ats;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.web.client.RestClient;

import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

class AtsServiceAuthorizationTest {
    @Test
    void serviceUsesOnlyAiClientAndDoesNotRequirePersistenceRepositories() {
        RestClient.Builder builder = mock(RestClient.Builder.class);
        when(builder.baseUrl(anyString())).thenReturn(builder);
        when(builder.build()).thenReturn(mock(RestClient.class));

        AtsService service = new AtsService(builder, "http://localhost:8001");

        org.junit.jupiter.api.Assertions.assertNotNull(service);
        verify(builder).baseUrl("http://localhost:8001");
        verify(builder).build();
    }
}
