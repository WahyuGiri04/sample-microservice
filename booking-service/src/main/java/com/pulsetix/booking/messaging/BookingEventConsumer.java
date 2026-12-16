package com.pulsetix.booking.messaging;

import com.pulsetix.booking.service.BookingConfirmationService;
import com.pulsetix.common.event.KafkaTopics;
import com.pulsetix.common.event.TicketReservedEvent;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

@Slf4j
@Component
@RequiredArgsConstructor
public class BookingEventConsumer {

    private final BookingConfirmationService confirmationService;
    private final BookingEventProducer eventProducer;
    private final ObjectMapper objectMapper;

    @KafkaListener(topics = KafkaTopics.TICKET_RESERVED, groupId = "${spring.kafka.consumer.group-id}")
    public void onTicketReserved(String payload) {
        TicketReservedEvent event = null;
        try {
            event = objectMapper.readValue(payload, TicketReservedEvent.class);
            confirmationService.confirmReservation(event);
        } catch (Exception ex) {
            log.error("Failed processing ticket.reserved message: {}", ex.getMessage(), ex);
            if (event != null) {
                confirmationService.compensateFailure(event, ex.getMessage());
            }
            String dltKey = event != null ? event.eventId().toString() : "unknown";
            eventProducer.publishToDlt(dltKey, payload);
        }
    }
}
