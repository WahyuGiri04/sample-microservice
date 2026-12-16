package com.pulsetix.booking.service;

import com.pulsetix.booking.messaging.BookingEventProducer;
import com.pulsetix.booking.redis.BookingRedisService;
import com.pulsetix.booking.repository.BookingRepository;
import com.pulsetix.common.event.TicketFailedEvent;
import com.pulsetix.common.event.TicketIssuedEvent;
import com.pulsetix.common.event.TicketReservedEvent;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Optional;

@Slf4j
@Service
@RequiredArgsConstructor
public class BookingConfirmationService {

    private final BookingRepository bookingRepository;
    private final BookingRedisService redisService;
    private final BookingEventProducer eventProducer;

    @Transactional
    public void confirmReservation(TicketReservedEvent event) {
        if (bookingRepository.findByIdempotencyKey(event.idempotencyKey()).isPresent()) {
            log.info("Skipping duplicate reservation for idempotencyKey={}", event.idempotencyKey());
            return;
        }

        Optional<Integer> availableOpt = bookingRepository.lockTierQuotaForUpdate(event.tierId());
        if (availableOpt.isEmpty() || availableOpt.get() < event.quantity()) {
            compensateFailure(event, "Insufficient database quota for tier " + event.tierId());
            return;
        }

        int updated = bookingRepository.decrementTierQuota(event.tierId(), event.quantity());
        if (updated == 0) {
            compensateFailure(event, "Concurrent quota update rejected for tier " + event.tierId());
            return;
        }

        Instant now = Instant.now();
        int inserted = bookingRepository.insertBookingIdempotent(
                event.bookingId(),
                event.idempotencyKey(),
                event.userId(),
                event.eventId(),
                event.tierId(),
                event.eventCategory(),
                event.quantity(),
                event.unitPrice(),
                event.totalAmount(),
                "ISSUED",
                null,
                event.reservedAt(),
                now
        );

        if (inserted == 0) {
            log.info("Idempotent insert skipped for idempotencyKey={}", event.idempotencyKey());
            return;
        }

        redisService.releaseHold(event.bookingId());
        eventProducer.publishIssued(new TicketIssuedEvent(
                event.bookingId(),
                event.userId(),
                event.eventId(),
                event.tierId(),
                event.eventCategory(),
                event.quantity(),
                event.totalAmount(),
                now
        ));
    }

    public void compensateFailure(TicketReservedEvent event, String reason) {
        log.warn("Compensating failed reservation bookingId={} reason={}", event.bookingId(), reason);
        redisService.rollbackStock(event.eventId(), event.tierId(), event.bookingId(), event.quantity());
        Instant now = Instant.now();
        bookingRepository.insertBookingIdempotent(
                event.bookingId(),
                event.idempotencyKey(),
                event.userId(),
                event.eventId(),
                event.tierId(),
                event.eventCategory(),
                event.quantity(),
                event.unitPrice(),
                event.totalAmount(),
                "FAILED",
                reason,
                event.reservedAt(),
                now
        );
        eventProducer.publishFailed(new TicketFailedEvent(
                event.bookingId(),
                event.idempotencyKey(),
                event.eventId(),
                event.tierId(),
                event.quantity(),
                reason,
                now
        ));
    }
}
