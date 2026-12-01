package com.example.demo.service;

import com.example.demo.audit.AuditOutcome;
import com.example.demo.audit.SecurityAuditService;
import com.example.demo.audit.SecurityEventType;
import com.example.demo.dto.UserDTO;
import com.example.demo.dto.UserRegistrationDto;
import com.example.demo.exception.EmailAlreadyExistsException;
import com.example.demo.exception.ResourceNotFoundException;
import com.example.demo.model.Role;
import com.example.demo.model.User;
import com.example.demo.repository.UserRepository;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
public class UserService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final MeterRegistry meterRegistry;
    private final SecurityAuditService securityAuditService;
    private final Counter registrationSuccessCounter;
    private final Counter registrationFailureCounter;

    public UserService(UserRepository userRepository, PasswordEncoder passwordEncoder, MeterRegistry meterRegistry) {
        this(userRepository, passwordEncoder, meterRegistry, null);
    }

    @Autowired
    public UserService(
            UserRepository userRepository,
            PasswordEncoder passwordEncoder,
            MeterRegistry meterRegistry,
            SecurityAuditService securityAuditService
    ) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.meterRegistry = meterRegistry;
        this.securityAuditService = securityAuditService;
        if (meterRegistry != null) {
            this.registrationSuccessCounter = Counter.builder("user.registration.total")
                    .tag("status", "success")
                    .description("Total number of successful user registrations")
                    .register(meterRegistry);
            this.registrationFailureCounter = Counter.builder("user.registration.total")
                    .tag("status", "failure")
                    .description("Total number of failed user registrations")
                    .register(meterRegistry);
        } else {
            this.registrationSuccessCounter = null;
            this.registrationFailureCounter = null;
        }
    }

    public UserDTO registerUser(UserRegistrationDto dto) {
        try {
            if (userRepository.existsByEmail(dto.email())) {
                throw new EmailAlreadyExistsException("Email already in use: " + dto.email());
            }

            User user = new User();
            user.setName(dto.name());
            user.setEmail(dto.email());
            user.setPassword(passwordEncoder.encode(dto.password()));
            user.setRole(dto.role() != null ? dto.role() : Role.ROLE_USER);

            User savedUser = userRepository.save(user);

            if (registrationSuccessCounter != null) {
                registrationSuccessCounter.increment();
            }

            if (securityAuditService != null) {
                securityAuditService.record(
                        SecurityEventType.USER_REGISTERED,
                        AuditOutcome.SUCCESS,
                        savedUser.getEmail(),
                        savedUser.getId(),
                        "user:" + savedUser.getId(),
                        Map.of("role", savedUser.getRole().name())
                );
            }

            return mapToDTO(savedUser);
        } catch (Exception e) {
            if (registrationFailureCounter != null) {
                registrationFailureCounter.increment();
            }
            if (securityAuditService != null) {
                securityAuditService.record(
                        SecurityEventType.USER_REGISTRATION_FAILED,
                        AuditOutcome.FAILURE,
                        dto != null ? dto.email() : "unknown",
                        null,
                        "auth:register",
                        Map.of("reason", e.getClass().getSimpleName())
                );
            }
            throw e;
        }
    }

    public List<UserDTO> getAllUsers() {
        return userRepository.findAll().stream()
                .map(this::mapToDTO)
                .collect(Collectors.toList());
    }

    public UserDTO getUserById(Long id) {
        User user = userRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("User not found with id: " + id));
        return mapToDTO(user);
    }

    public void deleteUser(Long id) {
        User user = userRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("User not found with id: " + id));
        userRepository.deleteById(id);

        if (securityAuditService != null) {
            securityAuditService.record(
                    SecurityEventType.USER_DELETED,
                    AuditOutcome.SUCCESS,
                    null,
                    null,
                    "user:" + id,
                    Map.of("deletedUserEmail", user.getEmail())
            );
        }
    }

    private UserDTO mapToDTO(User user) {
        UserDTO dto = new UserDTO();
        dto.setId(user.getId());
        dto.setName(user.getName());
        dto.setEmail(user.getEmail());
        dto.setRole(user.getRole() != null ? user.getRole().name() : null);
        return dto;
    }
}
