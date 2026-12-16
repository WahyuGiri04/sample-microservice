package com.pulsetix.booking.messaging;

import com.pulsetix.common.event.KafkaTopics;
import com.pulsetix.common.event.TicketFailedEvent;
import com.pulsetix.common.event.TicketIssuedEvent;
import com.pulsetix.common.event.TicketReservedEvent;
import lombok.RequiredArgsConstructor;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

@Component
@RequiredArgsConstructor
public class BookingEventProducer {

    private final KafkaTemplate<String, String> kafkaTemplate;
    private final ObjectMapper objectMapper;

    public void publishReserved(TicketReservedEvent event) {
        String payload = objectMapper.writeValueAsString(event);
        kafkaTemplate.send(KafkaTopics.TICKET_RESERVED, event.eventId().toString(), payload);
    }

    public void publishIssued(TicketIssuedEvent event) {
        String payload = objectMapper.writeValueAsString(event);
        kafkaTemplate.send(KafkaTopics.TICKET_ISSUED, event.eventId().toString(), payload);
    }

    public void publishFailed(TicketFailedEvent event) {
        String payload = objectMapper.writeValueAsString(event);
        kafkaTemplate.send(KafkaTopics.TICKET_FAILED, event.eventId().toString(), payload);
    }

    public void publishToDlt(String key, String rawPayload) {
        kafkaTemplate.send(KafkaTopics.TICKET_RESERVED_DLT, key, rawPayload);
    }
}
