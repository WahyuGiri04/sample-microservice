package com.pulsetix.analytics.streams;

import com.pulsetix.analytics.dto.LiveSalesWindow;
import com.pulsetix.common.event.KafkaTopics;
import com.pulsetix.common.event.TicketIssuedEvent;
import org.apache.kafka.common.serialization.Serdes;
import org.apache.kafka.streams.StreamsBuilder;
import org.apache.kafka.streams.StreamsConfig;
import org.apache.kafka.streams.TestInputTopic;
import org.apache.kafka.streams.TestOutputTopic;
import org.apache.kafka.streams.TopologyTestDriver;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.HashMap;
import java.util.Map;
import java.util.Properties;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class SalesVelocityTopologyTest {

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Test
    void aggregatesIssuedTicketsPerEventInOneMinuteTumblingWindow() {
        StreamsBuilder builder = new StreamsBuilder();
        Map<String, String> sinkStore = new HashMap<>();
        SalesVelocityTopology.buildTopology(builder, objectMapper, sinkStore::put);

        Properties props = new Properties();
        props.put(StreamsConfig.APPLICATION_ID_CONFIG, "test-sales-velocity");
        props.put(StreamsConfig.BOOTSTRAP_SERVERS_CONFIG, "dummy:9092");
        props.put(StreamsConfig.DEFAULT_KEY_SERDE_CLASS_CONFIG, Serdes.StringSerde.class);
        props.put(StreamsConfig.DEFAULT_VALUE_SERDE_CLASS_CONFIG, Serdes.StringSerde.class);

        UUID eventId = UUID.randomUUID();
        UUID tierId = UUID.randomUUID();
        Instant t1 = Instant.parse("2026-12-15T10:00:10Z");
        Instant t2 = Instant.parse("2026-12-15T10:00:40Z");

        try (TopologyTestDriver driver = new TopologyTestDriver(builder.build(), props)) {
            TestInputTopic<String, String> input = driver.createInputTopic(
                    KafkaTopics.TICKET_ISSUED,
                    Serdes.String().serializer(),
                    Serdes.String().serializer()
            );
            TestOutputTopic<String, String> output = driver.createOutputTopic(
                    SalesVelocityTopology.LIVE_SALES_OUTPUT_TOPIC,
                    Serdes.String().deserializer(),
                    Serdes.String().deserializer()
            );

            input.pipeInput(eventId.toString(), objectMapper.writeValueAsString(
                    new TicketIssuedEvent(UUID.randomUUID(), "u1", eventId, tierId, "CONCERT", 2, new BigDecimal("200000"), t1)
            ), t1);
            input.pipeInput(eventId.toString(), objectMapper.writeValueAsString(
                    new TicketIssuedEvent(UUID.randomUUID(), "u2", eventId, tierId, "CONCERT", 3, new BigDecimal("300000"), t2)
            ), t2);

            var records = output.readKeyValuesToList();
            assertThat(records).hasSize(2);

            LiveSalesWindow latest = objectMapper.readValue(records.getLast().value, LiveSalesWindow.class);
            assertThat(latest.eventId()).isEqualTo(eventId.toString());
            assertThat(latest.ticketsSold()).isEqualTo(5L);
            assertThat(latest.orderCount()).isEqualTo(2L);
            assertThat(latest.revenue()).isEqualByComparingTo("500000");
            assertThat(latest.windowStart()).isEqualTo(Instant.parse("2026-12-15T10:00:00Z"));
            assertThat(latest.windowEnd()).isEqualTo(Instant.parse("2026-12-15T10:01:00Z"));
            assertThat(sinkStore).containsKey(eventId.toString());
        }
    }
}
