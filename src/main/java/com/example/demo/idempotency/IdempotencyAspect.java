package com.example.demo.idempotency;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletRequest;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.util.Optional;

@Aspect
@Component
public class IdempotencyAspect {

    private static final Logger log = LoggerFactory.getLogger(IdempotencyAspect.class);
    private final IdempotencyService idempotencyService;
    private final ObjectMapper objectMapper;

    public IdempotencyAspect(IdempotencyService idempotencyService, ObjectMapper objectMapper) {
        this.idempotencyService = idempotencyService;
        this.objectMapper = objectMapper;
    }

    @Around("@annotation(idempotent)")
    public Object handleIdempotency(ProceedingJoinPoint joinPoint, Idempotent idempotent) throws Throwable {
        ServletRequestAttributes attributes = (ServletRequestAttributes) RequestContextHolder.getRequestAttributes();
        if (attributes == null) {
            return joinPoint.proceed();
        }

        HttpServletRequest request = attributes.getRequest();
        String key = request.getHeader(idempotent.headerName());

        // If no idempotency key is provided, proceed normally
        if (key == null || key.isBlank()) {
            return joinPoint.proceed();
        }

        // Check if response is already cached
        Optional<IdempotentResponse> cachedResponse = idempotencyService.getCachedResponse(key);
        if (cachedResponse.isPresent()) {
            IdempotentResponse resp = cachedResponse.get();
            log.info("Returning cached idempotent response for key: {}", key);
            return ResponseEntity.status(resp.statusCode())
                    .header("Idempotent-Replayed", "true")
                    .header(HttpHeaders.CONTENT_TYPE, resp.contentType() != null ? resp.contentType() : MediaType.APPLICATION_JSON_VALUE)
                    .body(resp.body());
        }

        // Acquire lock for in-flight request
        idempotencyService.acquireLock(key);

        try {
            Object result = joinPoint.proceed();

            if (result instanceof ResponseEntity<?> responseEntity) {
                int status = responseEntity.getStatusCode().value();
                Object body = responseEntity.getBody();
                
                String bodyStr;
                if (body == null) {
                    bodyStr = "";
                } else if (body instanceof String str) {
                    bodyStr = str;
                } else {
                    bodyStr = objectMapper.writeValueAsString(body);
                }

                String contentType = MediaType.APPLICATION_JSON_VALUE;
                if (responseEntity.getHeaders().getContentType() != null) {
                    contentType = responseEntity.getHeaders().getContentType().toString();
                }

                idempotencyService.saveResponse(key, new IdempotentResponse(status, bodyStr, contentType), idempotent.ttlSeconds());
            } else {
                idempotencyService.releaseLock(key);
            }

            return result;
        } catch (Throwable t) {
            idempotencyService.releaseLock(key);
            throw t;
        }
    }
}
