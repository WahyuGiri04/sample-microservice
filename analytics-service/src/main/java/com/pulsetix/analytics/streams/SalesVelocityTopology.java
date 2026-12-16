package com.pulsetix.analytics.streams;

import com.pulsetix.analytics.dto.LiveSalesWindow;
import com.pulsetix.common.event.KafkaTopics;
import com.pulsetix.common.event.TicketIssuedEvent;
import lombok.extern.slf4j.Slf4j;
import org.apache.kafka.common.serialization.Serdes;
import org.apache.kafka.streams.KeyValue;
import org.apache.kafka.streams.StreamsBuilder;
import org.apache.kafka.streams.kstream.Consumed;
import org.apache.kafka.streams.kstream.Grouped;
import org.apache.kafka.streams.kstream.KStream;
import org.apache.kafka.streams.kstream.Materialized;
import org.apache.kafka.streams.kstream.Produced;
import org.apache.kafka.streams.kstream.TimeWindows;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.kafka.annotation.EnableKafkaStreams;
import tools.jackson.databind.ObjectMapper;

import java.time.Duration;

@Slf4j
@Configuration
@EnableKafkaStreams
public class SalesVelocityTopology {

    public static final String LIVE_SALES_OUTPUT_TOPIC = "analytics.live.sales";
    public static final String LIVE_SALES_REDIS_PREFIX = "analytics:live:";

    @Bean
    public KStream<String, String> buildSalesVelocityStream(
            StreamsBuilder builder,
            ObjectMapper objectMapper,
            StringRedisTemplate redisTemplate
    ) {
        return buildTopology(builder, objectMapper, (eventId, json) -> {
            if (redisTemplate != null) {
                redisTemplate.opsForValue().set(LIVE_SALES_REDIS_PREFIX + eventId, json, Duration.ofMinutes(15));
            }
        });
    }

    static KStream<String, String> buildTopology(
            StreamsBuilder builder,
            ObjectMapper objectMapper,
            LiveMetricSink sink
    ) {
        KStream<String, String> issuedStream = builder.stream(
                KafkaTopics.TICKET_ISSUED,
                Consumed.with(Serdes.String(), Serdes.String())
        );

        KStream<String, String> aggregated = issuedStream
                .filter((key, json) -> parseEvent(objectMapper, json) != null)
                .groupByKey(Grouped.with(Serdes.String(), Serdes.String()))
                .windowedBy(TimeWindows.ofSizeWithNoGrace(Duration.ofMinutes(1)))
                .aggregate(
                        () -> serializeWindow(objectMapper, LiveSalesWindow.empty("")),
                        (eventId, eventJson, currentJson) -> {
                            TicketIssuedEvent event = parseEvent(objectMapper, eventJson);
                            LiveSalesWindow current = parseWindow(objectMapper, currentJson, eventId);
                            LiveSalesWindow updated = event == null
                                    ? current
                                    : current.add(event.quantity(), event.totalAmount());
                            return serializeWindow(objectMapper, updated);
                        },
                        Materialized.with(Serdes.String(), Serdes.String())
                )
                .toStream()
                .map((windowedKey, valueJson) -> {
                    String eventId = windowedKey.key();
                    LiveSalesWindow base = parseWindow(objectMapper, valueJson, eventId);
                    LiveSalesWindow withBounds = base.withWindow(
                            windowedKey.window().startTime(),
                            windowedKey.window().endTime()
                    );
                    String finalJson = serializeWindow(objectMapper, withBounds);
                    sink.save(eventId, finalJson);
                    return KeyValue.pair(eventId, finalJson);
                });

        aggregated.to(LIVE_SALES_OUTPUT_TOPIC, Produced.with(Serdes.String(), Serdes.String()));
        return aggregated;
    }

    private static TicketIssuedEvent parseEvent(ObjectMapper mapper, String json) {
        try {
            return mapper.readValue(json, TicketIssuedEvent.class);
        } catch (Exception ex) {
            log.warn("Skipping malformed ticket.issued payload: {}", ex.getMessage());
            return null;
        }
    }

    private static LiveSalesWindow parseWindow(ObjectMapper mapper, String json, String eventId) {
        try {
            LiveSalesWindow parsed = mapper.readValue(json, LiveSalesWindow.class);
            if (parsed.eventId() == null || parsed.eventId().isBlank()) {
                return new LiveSalesWindow(eventId, parsed.ticketsSold(), parsed.revenue(),
                        parsed.orderCount(), parsed.windowStart(), parsed.windowEnd());
            }
            return parsed;
        } catch (Exception ex) {
            return LiveSalesWindow.empty(eventId);
        }
    }

    private static String serializeWindow(ObjectMapper mapper, LiveSalesWindow window) {
        return mapper.writeValueAsString(window);
    }

    @FunctionalInterface
    interface LiveMetricSink {
        void save(String eventId, String payloadJson);
    }
}
