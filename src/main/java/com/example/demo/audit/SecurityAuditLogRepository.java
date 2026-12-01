package com.example.demo.audit;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface SecurityAuditLogRepository extends JpaRepository<SecurityAuditLog, Long> {

    Page<SecurityAuditLog> findByEventTypeOrderByOccurredAtDesc(SecurityEventType eventType, Pageable pageable);

    Page<SecurityAuditLog> findByActorEmailIgnoreCaseOrderByOccurredAtDesc(String actorEmail, Pageable pageable);

    Page<SecurityAuditLog> findAllByOrderByOccurredAtDesc(Pageable pageable);

    List<SecurityAuditLog> findByEventType(SecurityEventType eventType);
}
