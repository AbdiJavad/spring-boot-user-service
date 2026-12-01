package com.example.demo.audit;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Map;

@Service
@RequiredArgsConstructor
@Slf4j
public class SecurityAuditService {

    private final SecurityAuditLogRepository auditLogRepository;
    private final RequestMetadataExtractor metadataExtractor;
    private final ObjectMapper objectMapper;

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void record(
            SecurityEventType eventType,
            AuditOutcome outcome,
            String actorEmail,
            Long actorUserId,
            String targetResource,
            Map<String, Object> details
    ) {
        if (auditLogRepository == null) {
            return;
        }
        try {
            var meta = metadataExtractor != null ? metadataExtractor.extract() : null;
            String resolvedActor = (actorEmail != null && !actorEmail.isBlank())
                    ? actorEmail
                    : (meta != null ? meta.currentActorEmail() : null);

            SecurityAuditLog entry = SecurityAuditLog.builder()
                    .eventType(eventType)
                    .outcome(outcome)
                    .actorEmail(resolvedActor)
                    .actorUserId(actorUserId)
                    .targetResource(targetResource)
                    .ipAddress(meta != null ? meta.ipAddress() : null)
                    .userAgent(meta != null ? meta.userAgent() : null)
                    .details(serializeDetails(details))
                    .occurredAt(Instant.now())
                    .build();

            auditLogRepository.save(entry);
        } catch (Exception ex) {
            log.error("CRITICAL: Failed to persist security audit event [{}]: {}", eventType, ex.getMessage(), ex);
        }
    }

    @Transactional(readOnly = true)
    public Page<SecurityAuditLog> searchLogs(SecurityEventType eventType, String actorEmail, Pageable pageable) {
        if (eventType != null) {
            return auditLogRepository.findByEventTypeOrderByOccurredAtDesc(eventType, pageable);
        }
        if (actorEmail != null && !actorEmail.isBlank()) {
            return auditLogRepository.findByActorEmailIgnoreCaseOrderByOccurredAtDesc(actorEmail.trim(), pageable);
        }
        return auditLogRepository.findAllByOrderByOccurredAtDesc(pageable);
    }

    private String serializeDetails(Map<String, Object> details) {
        if (details == null || details.isEmpty()) {
            return null;
        }
        try {
            return objectMapper != null ? objectMapper.writeValueAsString(details) : details.toString();
        } catch (JsonProcessingException e) {
            return details.toString();
        }
    }
}
