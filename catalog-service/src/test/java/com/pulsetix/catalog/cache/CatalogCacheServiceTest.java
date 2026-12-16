package com.pulsetix.catalog.cache;

import com.pulsetix.catalog.dto.EventResponse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CatalogCacheServiceTest {

    @Mock
    private StringRedisTemplate redisTemplate;

    @Mock
    private ValueOperations<String, String> valueOperations;

    private CatalogCacheService cacheService;
    private final ObjectMapper objectMapper = new ObjectMapper();

    @BeforeEach
    void setUp() {
        cacheService = new CatalogCacheService(redisTemplate, objectMapper);
    }

    @Test
    void putEventStoresWithJitteredTtlAndGetEventDeserializesHit() {
        when(redisTemplate.opsForValue()).thenReturn(valueOperations);

        UUID eventId = UUID.randomUUID();
        EventResponse event = new EventResponse(
                eventId, "Night Run", "5K", "Senayan", "SPORTS",
                Instant.parse("2027-01-10T10:00:00Z"), false, 0, "PUBLISHED",
                List.of(new EventResponse.TierResponse(UUID.randomUUID(), "Reg", BigDecimal.TEN, BigDecimal.TEN, 100, 100))
        );

        cacheService.putEvent(event);

        ArgumentCaptor<String> jsonCaptor = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<Duration> ttlCaptor = ArgumentCaptor.forClass(Duration.class);
        verify(valueOperations).set(eq("cache:event:" + eventId), jsonCaptor.capture(), ttlCaptor.capture());

        assertThat(ttlCaptor.getValue()).isBetween(Duration.ofSeconds(300), Duration.ofSeconds(360));

        when(valueOperations.get("cache:event:" + eventId)).thenReturn(jsonCaptor.getValue());
        Optional<EventResponse> cached = cacheService.getEvent(eventId);
        assertThat(cached).isPresent();
        assertThat(cached.get().title()).isEqualTo("Night Run");
    }

    @Test
    void initializeTierStockUsesExpectedKeyFormat() {
        when(redisTemplate.opsForValue()).thenReturn(valueOperations);
        UUID eventId = UUID.randomUUID();
        UUID tierId = UUID.randomUUID();

        cacheService.initializeTierStock(eventId, tierId, 250);

        verify(valueOperations).set("stock:event:" + eventId + ":tier:" + tierId, "250");
    }
}
