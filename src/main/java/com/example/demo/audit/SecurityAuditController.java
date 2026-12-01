package com.example.demo.audit;

import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin/audit-logs")
@RequiredArgsConstructor
@PreAuthorize("hasRole('ADMIN')")
public class SecurityAuditController {

    private final SecurityAuditService securityAuditService;

    @GetMapping
    public Page<SecurityAuditLog> getAuditLogs(
            @RequestParam(required = false) SecurityEventType eventType,
            @RequestParam(required = false) String actorEmail,
            @PageableDefault(size = 20) Pageable pageable
    ) {
        return securityAuditService.searchLogs(eventType, actorEmail, pageable);
    }
}
