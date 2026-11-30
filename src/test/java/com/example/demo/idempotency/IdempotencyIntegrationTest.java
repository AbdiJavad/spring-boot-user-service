package com.example.demo.idempotency;

import com.example.demo.AbstractIntegrationTest;
import com.example.demo.dto.UserRegistrationDto;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.util.UUID;

import static org.hamcrest.Matchers.is;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@AutoConfigureMockMvc
class IdempotencyIntegrationTest extends AbstractIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private IdempotencyService idempotencyService;

    @Test
    @DisplayName("Should process first request and replay identical response on subsequent request with same idempotency key")
    void shouldReplayResponse_WhenIdempotencyKeyRepeated() throws Exception {
        String idempotencyKey = UUID.randomUUID().toString();
        String uniqueUser = "idem" + UUID.randomUUID().toString().substring(0, 8);
        String uniqueEmail = uniqueUser + "@example.com";

        UserRegistrationDto request = new UserRegistrationDto(
                uniqueUser,
                uniqueEmail,
                "StrongP@ss123"
        );
        String payload = objectMapper.writeValueAsString(request);

        // 1. First execution -> Processed normally
        mockMvc.perform(post("/api/users/register")
                        .header("Idempotency-Key", idempotencyKey)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isCreated())
                .andExpect(header().doesNotExist("Idempotent-Replayed"))
                .andExpect(jsonPath("$.email", is(uniqueEmail)));

        // 2. Second execution with same key -> Replayed from Redis
        mockMvc.perform(post("/api/users/register")
                        .header("Idempotency-Key", idempotencyKey)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isCreated())
                .andExpect(header().string("Idempotent-Replayed", "true"))
                .andExpect(jsonPath("$.email", is(uniqueEmail)));
    }

    @Test
    @DisplayName("Should return 409 Conflict when concurrent request acquires lock for same key")
    void shouldReturnConflict_WhenLockAlreadyAcquired() throws Exception {
        String idempotencyKey = UUID.randomUUID().toString();

        // Lock acquired directly in Redis
        idempotencyService.acquireLock(idempotencyKey);

        UserRegistrationDto request = new UserRegistrationDto(
                "concurrentUser",
                "concurrent." + UUID.randomUUID().toString().substring(0, 8) + "@example.com",
                "StrongP@ss123"
        );

        mockMvc.perform(post("/api/users/register")
                        .header("Idempotency-Key", idempotencyKey)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status", is(409)));
    }
}
