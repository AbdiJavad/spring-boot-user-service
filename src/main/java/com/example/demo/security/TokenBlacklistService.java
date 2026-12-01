package com.example.demo.security;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.util.Date;
import java.util.concurrent.TimeUnit;

@Service
public class TokenBlacklistService {

    private static final Logger log = LoggerFactory.getLogger(TokenBlacklistService.class);
    private static final String BLACKLIST_PREFIX = "blacklist:token:";
    private static final String BLACKLIST_OPERATIONS_METRIC = "security.token.blacklist.operations";
    private static final String BLACKLIST_LOOKUPS_METRIC = "security.token.blacklist.lookups";

    private final StringRedisTemplate redisTemplate;
    private final JwtService jwtService;
    private final Counter blacklistSuccessCounter;
    private final Counter blacklistFailureCounter;
    private final Counter blacklistLookupHitCounter;
    private final Counter blacklistLookupMissCounter;
    private final Counter blacklistLookupErrorCounter;

    public TokenBlacklistService(
            StringRedisTemplate redisTemplate,
            JwtService jwtService,
            MeterRegistry meterRegistry
    ) {
        this.redisTemplate = redisTemplate;
        this.jwtService = jwtService;

        this.blacklistSuccessCounter = Counter.builder(BLACKLIST_OPERATIONS_METRIC)
                .tag("operation", "blacklist")
                .tag("status", "success")
                .description("Successful token blacklist operations")
                .register(meterRegistry);

        this.blacklistFailureCounter = Counter.builder(BLACKLIST_OPERATIONS_METRIC)
                .tag("operation", "blacklist")
                .tag("status", "failure")
                .description("Failed token blacklist operations")
                .register(meterRegistry);

        this.blacklistLookupHitCounter = Counter.builder(BLACKLIST_LOOKUPS_METRIC)
                .tag("result", "hit")
                .description("Blacklist lookups finding a revoked token")
                .register(meterRegistry);

        this.blacklistLookupMissCounter = Counter.builder(BLACKLIST_LOOKUPS_METRIC)
                .tag("result", "miss")
                .description("Blacklist lookups finding no revoked token")
                .register(meterRegistry);

        this.blacklistLookupErrorCounter = Counter.builder(BLACKLIST_LOOKUPS_METRIC)
                .tag("result", "error")
                .description("Blacklist lookups failing because of Redis errors")
                .register(meterRegistry);
    }

    public void blacklistToken(String token) {
        try {
            String jti = jwtService.extractJti(token);
            if (jti == null || jti.isBlank()) {
                log.warn("Cannot blacklist token: missing jti");
                blacklistFailureCounter.increment();
                return;
            }

            Date expiration = jwtService.extractExpiration(token);
            long ttlMillis = expiration.getTime() - System.currentTimeMillis();

            if (ttlMillis > 0) {
                redisTemplate.opsForValue().set(
                        BLACKLIST_PREFIX + jti,
                        "revoked",
                        ttlMillis,
                        TimeUnit.MILLISECONDS
                );
                blacklistSuccessCounter.increment();
                log.info("Blacklisted token for {} ms", ttlMillis);
            } else {
                blacklistFailureCounter.increment();
                log.warn("Cannot blacklist expired token");
            }
        } catch (Exception e) {
            blacklistFailureCounter.increment();
            log.error("Failed to blacklist token", e);
        }
    }

    public boolean isBlacklisted(String jti) {
        if (jti == null || jti.isBlank()) {
            blacklistLookupMissCounter.increment();
            return false;
        }

        try {
            Boolean hasKey = redisTemplate.hasKey(BLACKLIST_PREFIX + jti);
            if (Boolean.TRUE.equals(hasKey)) {
                blacklistLookupHitCounter.increment();
                return true;
            }

            blacklistLookupMissCounter.increment();
            return false;
        } catch (Exception e) {
            blacklistLookupErrorCounter.increment();
            log.error("Redis connection failure while checking token blacklist", e);
            // Fail-open strategy to avoid total auth downtime during Redis hiccups
            return false;
        }
    }
}
