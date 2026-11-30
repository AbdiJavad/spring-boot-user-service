package com.example.demo.idempotency;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.Optional;

@Service
public class IdempotencyService {

    private static final Logger log = LoggerFactory.getLogger(IdempotencyService.class);
    private static final String LOCK_PREFIX = "idempotency:lock:";
    private static final String RESPONSE_PREFIX = "idempotency:response:";

    private final StringRedisTemplate redisTemplate;
    private final ObjectMapper objectMapper;

    public IdempotencyService(StringRedisTemplate redisTemplate, ObjectMapper objectMapper) {
        this.redisTemplate = redisTemplate;
        this.objectMapper = objectMapper;
    }

    public Optional<IdempotentResponse> getCachedResponse(String idempotencyKey) {
        String key = RESPONSE_PREFIX + idempotencyKey;
        String rawJson = redisTemplate.opsForValue().get(key);
        if (rawJson == null) {
            return Optional.empty();
        }
        try {
            return Optional.of(objectMapper.readValue(rawJson, IdempotentResponse.class));
        } catch (JsonProcessingException e) {
            log.error("Failed to deserialize cached idempotent response for key: {}", idempotencyKey, e);
            return Optional.empty();
        }
    }

    public void acquireLock(String idempotencyKey) {
        String key = LOCK_PREFIX + idempotencyKey;
        Boolean acquired = redisTemplate.opsForValue().setIfAbsent(key, "IN_PROGRESS", Duration.ofSeconds(60));
        if (Boolean.FALSE.equals(acquired)) {
            throw new IdempotencyConflictException("A request with Idempotency-Key [" + idempotencyKey + "] is currently being processed.");
        }
    }

    public void saveResponse(String idempotencyKey, IdempotentResponse response, long ttlSeconds) {
        String respKey = RESPONSE_PREFIX + idempotencyKey;
        try {
            String json = objectMapper.writeValueAsString(response);
            redisTemplate.opsForValue().set(respKey, json, Duration.ofSeconds(ttlSeconds));
        } catch (JsonProcessingException e) {
            log.error("Failed to serialize idempotent response for key: {}", idempotencyKey, e);
        } finally {
            releaseLock(idempotencyKey);
        }
    }

    public void releaseLock(String idempotencyKey) {
        redisTemplate.delete(LOCK_PREFIX + idempotencyKey);
    }
}
