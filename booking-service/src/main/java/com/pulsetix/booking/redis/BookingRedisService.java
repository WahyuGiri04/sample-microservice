package com.pulsetix.booking.redis;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.UUID;

@Service
public class BookingRedisService {

    private static final String STOCK_KEY_FORMAT = "stock:event:%s:tier:%s";
    private static final String HOLD_KEY_FORMAT = "hold:booking:%s";
    private static final String RATE_LIMIT_KEY_FORMAT = "ratelimit:booking:%s";

    private final StringRedisTemplate redisTemplate;
    private final DefaultRedisScript<Long> reserveStockScript;
    private final DefaultRedisScript<Long> rateLimitScript;
    private final int maxRequestsPerWindow;
    private final int rateLimitWindowSeconds;
    private final int holdTtlSeconds;

    public BookingRedisService(
            StringRedisTemplate redisTemplate,
            @Qualifier("reserveStockScript") DefaultRedisScript<Long> reserveStockScript,
            @Qualifier("rateLimitScript") DefaultRedisScript<Long> rateLimitScript,
            @Value("${pulsetix.booking.rate-limit.max-requests:10}") int maxRequestsPerWindow,
            @Value("${pulsetix.booking.rate-limit.window-seconds:60}") int rateLimitWindowSeconds,
            @Value("${pulsetix.booking.hold-ttl-seconds:300}") int holdTtlSeconds
    ) {
        this.redisTemplate = redisTemplate;
        this.reserveStockScript = reserveStockScript;
        this.rateLimitScript = rateLimitScript;
        this.maxRequestsPerWindow = maxRequestsPerWindow;
        this.rateLimitWindowSeconds = rateLimitWindowSeconds;
        this.holdTtlSeconds = holdTtlSeconds;
    }

    public boolean allowRequest(String userId) {
        String key = RATE_LIMIT_KEY_FORMAT.formatted(userId);
        Long allowed = redisTemplate.execute(
                rateLimitScript,
                List.of(key),
                String.valueOf(maxRequestsPerWindow),
                String.valueOf(rateLimitWindowSeconds)
        );
        return allowed != null && allowed == 1L;
    }

    public long reserveStock(UUID eventId, UUID tierId, UUID bookingId, int quantity) {
        String stockKey = STOCK_KEY_FORMAT.formatted(eventId, tierId);
        String holdKey = HOLD_KEY_FORMAT.formatted(bookingId);
        Long result = redisTemplate.execute(
                reserveStockScript,
                List.of(stockKey, holdKey),
                String.valueOf(quantity),
                String.valueOf(holdTtlSeconds)
        );
        return result == null ? -2L : result;
    }

    public void rollbackStock(UUID eventId, UUID tierId, UUID bookingId, int quantity) {
        String stockKey = STOCK_KEY_FORMAT.formatted(eventId, tierId);
        String holdKey = HOLD_KEY_FORMAT.formatted(bookingId);
        redisTemplate.opsForValue().increment(stockKey, quantity);
        redisTemplate.delete(holdKey);
    }

    public void releaseHold(UUID bookingId) {
        redisTemplate.delete(HOLD_KEY_FORMAT.formatted(bookingId));
    }
}
