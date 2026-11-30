package com.example.demo.model;

import com.example.demo.AbstractIntegrationTest;
import com.example.demo.repository.UserRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;

@Transactional
class UserAuditingIntegrationTest extends AbstractIntegrationTest {

    @Autowired
    private UserRepository userRepository;

    @Test
    @DisplayName("Should populate audit fields with SYSTEM when unauthenticated")
    void shouldPopulateAuditFieldsWithSystemWhenUnauthenticated() {
        User user = User.builder()
                .name("Max Mustermann")
                .email("max.mustermann@example.de")
                .password("SecureP@ss123")
                .role(Role.ROLE_USER)
                .build();

        User savedUser = userRepository.saveAndFlush(user);

        assertThat(savedUser.getCreatedAt()).isNotNull();
        assertThat(savedUser.getUpdatedAt()).isNotNull();
        assertThat(savedUser.getCreatedBy()).isEqualTo("SYSTEM");
        assertThat(savedUser.getUpdatedBy()).isEqualTo("SYSTEM");
    }

    @Test
    @WithMockUser(username = "admin@example.de")
    @DisplayName("Should update updatedBy with authenticated user identity")
    void shouldUpdateUpdatedByWithAuthenticatedUser() {
        User user = User.builder()
                .name("Erika Mustermann")
                .email("erika.mustermann@example.de")
                .password("SecureP@ss123")
                .role(Role.ROLE_USER)
                .build();

        User savedUser = userRepository.saveAndFlush(user);
        assertThat(savedUser.getCreatedBy()).isEqualTo("admin@example.de");

        savedUser.setName("Erika Schmidt");
        User updatedUser = userRepository.saveAndFlush(savedUser);

        assertThat(updatedUser.getUpdatedBy()).isEqualTo("admin@example.de");
        assertThat(updatedUser.getUpdatedAt()).isNotNull();
    }
}
