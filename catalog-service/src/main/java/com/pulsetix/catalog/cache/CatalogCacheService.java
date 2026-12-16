package com.pulsetix.catalog.cache;

import com.pulsetix.catalog.dto.EventResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import tools.jackson.databind.ObjectMapper;

import java.time.Duration;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

@Slf4j
@Service
@RequiredArgsConstructor
public class CatalogCacheService {

    private static final String EVENT_CACHE_PREFIX = "cache:event:";
    private static final String STOCK_KEY_FORMAT = "stock:event:%s:tier:%s";
    private static final long BASE_TTL_SECONDS = 300L;
    private static final long JITTER_MAX_SECONDS = 60L;

    private final StringRedisTemplate redisTemplate;
    private final ObjectMapper objectMapper;

    public Optional<EventResponse> getEvent(UUID eventId) {
        String raw = redisTemplate.opsForValue().get(EVENT_CACHE_PREFIX + eventId);
        if (raw == null) {
            return Optional.empty();
        }
        try {
            return Optional.of(objectMapper.readValue(raw, EventResponse.class));
        } catch (Exception ex) {
            log.warn("Failed to deserialize cached event {}: {}", eventId, ex.getMessage());
            evictEvent(eventId);
            return Optional.empty();
        }
    }

    public void putEvent(EventResponse event) {
        long jitter = ThreadLocalRandom.current().nextLong(JITTER_MAX_SECONDS + 1);
        Duration ttl = Duration.ofSeconds(BASE_TTL_SECONDS + jitter);
        String payload = objectMapper.writeValueAsString(event);
        redisTemplate.opsForValue().set(EVENT_CACHE_PREFIX + event.id(), payload, ttl);
    }

    public void evictEvent(UUID eventId) {
        redisTemplate.delete(EVENT_CACHE_PREFIX + eventId);
    }

    public void initializeTierStock(UUID eventId, UUID tierId, int availableQuota) {
        String key = STOCK_KEY_FORMAT.formatted(eventId, tierId);
        redisTemplate.opsForValue().set(key, String.valueOf(availableQuota));
    }
}
