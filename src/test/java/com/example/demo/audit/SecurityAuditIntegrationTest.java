package com.example.demo.audit;

import com.example.demo.AbstractIntegrationTest;
import com.example.demo.dto.UserRegistrationDto;
import com.example.demo.model.Role;
import com.example.demo.model.User;
import com.example.demo.repository.UserRepository;
import com.example.demo.service.RefreshTokenService;
import com.example.demo.service.UserService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class SecurityAuditIntegrationTest extends AbstractIntegrationTest {

    @Autowired
    private SecurityAuditLogRepository auditLogRepository;

    @Autowired
    private UserService userService;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private RefreshTokenService refreshTokenService;

    @Autowired
    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        auditLogRepository.deleteAll();
    }

    @Test
    void shouldRecordAuditEventsForRegistrationAndTokenReuseAlert() {
        String email = "audit-test-" + System.nanoTime() + "@example.com";
        userService.registerUser(new UserRegistrationDto("Audit User", email, "Str0ngP@ssword!", Role.ROLE_USER));

        assertThat(auditLogRepository.findByEventType(SecurityEventType.USER_REGISTERED))
                .anyMatch(log -> email.equals(log.getActorEmail()) && log.getOutcome() == AuditOutcome.SUCCESS);

        User user = userRepository.findByEmail(email).orElseThrow();
        var initialToken = refreshTokenService.createRefreshToken(user);
        refreshTokenService.rotate(initialToken.rawToken());

        assertThat(auditLogRepository.findByEventType(SecurityEventType.TOKEN_REFRESHED))
                .anyMatch(log -> email.equals(log.getActorEmail()));

        assertThatThrownBy(() -> refreshTokenService.rotate(initialToken.rawToken()))
                .isInstanceOf(RuntimeException.class);

        assertThat(auditLogRepository.findByEventType(SecurityEventType.TOKEN_REUSE_DETECTED))
                .anyMatch(log -> email.equals(log.getActorEmail()) && log.getOutcome() == AuditOutcome.ALERT);
    }

    @Test
    @WithMockUser(username = "admin@example.com", roles = "ADMIN")
    void shouldAllowAdminToQueryAuditLogs() throws Exception {
        mockMvc.perform(get("/api/admin/audit-logs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content").isArray());
    }

    @Test
    @WithMockUser(username = "user@example.com", roles = "USER")
    void shouldDenyRegularUserFromQueryingAuditLogs() throws Exception {
        mockMvc.perform(get("/api/admin/audit-logs"))
                .andExpect(status().isForbidden());
    }
}
