package com.example.demo.audit;

import lombok.RequiredArgsConstructor;
import org.springframework.context.event.EventListener;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.authentication.event.AbstractAuthenticationFailureEvent;
import org.springframework.security.authentication.event.AuthenticationSuccessEvent;
import org.springframework.stereotype.Component;

import java.util.Map;

@Component
@RequiredArgsConstructor
public class AuthenticationAuditListener {

    private final SecurityAuditService securityAuditService;

    @EventListener
    public void onAuthenticationSuccess(AuthenticationSuccessEvent event) {
        if (!(event.getAuthentication() instanceof UsernamePasswordAuthenticationToken)) {
            return;
        }
        String email = event.getAuthentication().getName();
        securityAuditService.record(
                SecurityEventType.LOGIN_SUCCESS,
                AuditOutcome.SUCCESS,
                email,
                null,
                "auth:login",
                Map.of("mechanism", "password")
        );
    }

    @EventListener
    public void onAuthenticationFailure(AbstractAuthenticationFailureEvent event) {
        String email = event.getAuthentication() != null ? event.getAuthentication().getName() : "unknown";
        String reason = event.getException() != null ? event.getException().getClass().getSimpleName() : "UnknownError";

        securityAuditService.record(
                SecurityEventType.LOGIN_FAILURE,
                AuditOutcome.FAILURE,
                email,
                null,
                "auth:login",
                Map.of("reason", reason)
        );
    }
}
