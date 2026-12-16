package com.pulsetix.booking.service;

import com.pulsetix.booking.messaging.BookingEventProducer;
import com.pulsetix.booking.redis.BookingRedisService;
import com.pulsetix.booking.repository.BookingRepository;
import com.pulsetix.common.event.TicketReservedEvent;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class BookingConfirmationServiceTest {

    @Mock
    private BookingRepository bookingRepository;
    @Mock
    private BookingRedisService redisService;
    @Mock
    private BookingEventProducer eventProducer;

    private BookingConfirmationService confirmationService;

    @BeforeEach
    void setUp() {
        confirmationService = new BookingConfirmationService(bookingRepository, redisService, eventProducer);
    }

    @Test
    void confirmsOrderWithPessimisticLockAndPublishesIssuedEvent() {
        TicketReservedEvent event = sampleEvent();
        when(bookingRepository.findByIdempotencyKey(event.idempotencyKey())).thenReturn(Optional.empty());
        when(bookingRepository.lockTierQuotaForUpdate(event.tierId())).thenReturn(Optional.of(10));
        when(bookingRepository.decrementTierQuota(event.tierId(), event.quantity())).thenReturn(1);
        when(bookingRepository.insertBookingIdempotent(
                eq(event.bookingId()), eq(event.idempotencyKey()), eq(event.userId()),
                eq(event.eventId()), eq(event.tierId()), eq(event.eventCategory()),
                eq(event.quantity()), eq(event.unitPrice()), eq(event.totalAmount()),
                eq("ISSUED"), isNull(), eq(event.reservedAt()), any()
        )).thenReturn(1);

        confirmationService.confirmReservation(event);

        verify(redisService).releaseHold(event.bookingId());
        verify(eventProducer).publishIssued(any());
        verify(eventProducer, never()).publishFailed(any());
    }

    @Test
    void compensatesRedisAndPublishesFailedWhenDbQuotaInsufficient() {
        TicketReservedEvent event = sampleEvent();
        when(bookingRepository.findByIdempotencyKey(event.idempotencyKey())).thenReturn(Optional.empty());
        when(bookingRepository.lockTierQuotaForUpdate(event.tierId())).thenReturn(Optional.of(1));

        confirmationService.confirmReservation(event);

        verify(redisService).rollbackStock(event.eventId(), event.tierId(), event.bookingId(), event.quantity());
        verify(bookingRepository).insertBookingIdempotent(
                eq(event.bookingId()), eq(event.idempotencyKey()), eq(event.userId()),
                eq(event.eventId()), eq(event.tierId()), eq(event.eventCategory()),
                eq(event.quantity()), eq(event.unitPrice()), eq(event.totalAmount()),
                eq("FAILED"), anyString(), eq(event.reservedAt()), any()
        );
        verify(eventProducer).publishFailed(any());
        verify(bookingRepository, never()).decrementTierQuota(any(), anyInt());
    }

    private TicketReservedEvent sampleEvent() {
        return new TicketReservedEvent(
                UUID.randomUUID(), "idem-123", "user-9",
                UUID.randomUUID(), UUID.randomUUID(), "CONCERT",
                2, new BigDecimal("100000"), new BigDecimal("200000"), Instant.now()
        );
    }
}
