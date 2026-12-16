package com.pulsetix.booking.service;

import com.pulsetix.booking.dto.BookingResponse;
import com.pulsetix.booking.dto.CreateBookingRequest;
import com.pulsetix.booking.messaging.BookingEventProducer;
import com.pulsetix.booking.redis.BookingRedisService;
import com.pulsetix.booking.repository.BookingRepository;
import com.pulsetix.booking.web.OutOfStockException;
import com.pulsetix.booking.web.RateLimitExceededException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class BookingServiceTest {

    @Mock
    private BookingRepository bookingRepository;
    @Mock
    private BookingRedisService redisService;
    @Mock
    private BookingEventProducer eventProducer;

    private BookingService bookingService;

    @BeforeEach
    void setUp() {
        bookingService = new BookingService(bookingRepository, redisService, eventProducer);
    }

    @Test
    void rejectsWhenRateLimitExceeded() {
        CreateBookingRequest req = new CreateBookingRequest(
                "user-1", UUID.randomUUID(), UUID.randomUUID(), "CONCERT", 2, new BigDecimal("100000")
        );
        when(bookingRepository.findByIdempotencyKey("key-1")).thenReturn(Optional.empty());
        when(redisService.allowRequest("user-1")).thenReturn(false);

        assertThatThrownBy(() -> bookingService.reserve("key-1", req))
                .isInstanceOf(RateLimitExceededException.class);
        verify(redisService, never()).reserveStock(any(), any(), any(), eq(2));
    }

    @Test
    void rejectsOutOfStockWithoutPublishingKafka() {
        UUID eventId = UUID.randomUUID();
        UUID tierId = UUID.randomUUID();
        CreateBookingRequest req = new CreateBookingRequest(
                "user-1", eventId, tierId, "CONCERT", 5, new BigDecimal("100000")
        );
        when(bookingRepository.findByIdempotencyKey("key-2")).thenReturn(Optional.empty());
        when(redisService.allowRequest("user-1")).thenReturn(true);
        when(redisService.reserveStock(eq(eventId), eq(tierId), any(), eq(5))).thenReturn(-1L);

        assertThatThrownBy(() -> bookingService.reserve("key-2", req))
                .isInstanceOf(OutOfStockException.class);
        verify(eventProducer, never()).publishReserved(any());
    }

    @Test
    void rollsBackRedisStockWhenKafkaPublishFails() {
        UUID eventId = UUID.randomUUID();
        UUID tierId = UUID.randomUUID();
        CreateBookingRequest req = new CreateBookingRequest(
                "user-1", eventId, tierId, "CONCERT", 2, new BigDecimal("100000")
        );
        when(bookingRepository.findByIdempotencyKey("key-3")).thenReturn(Optional.empty());
        when(redisService.allowRequest("user-1")).thenReturn(true);
        when(redisService.reserveStock(eq(eventId), eq(tierId), any(), eq(2))).thenReturn(10L);
        doThrow(new RuntimeException("Kafka unavailable")).when(eventProducer).publishReserved(any());

        assertThatThrownBy(() -> bookingService.reserve("key-3", req))
                .isInstanceOf(RuntimeException.class)
                .hasMessage("Kafka unavailable");
        verify(redisService).rollbackStock(eq(eventId), eq(tierId), any(), eq(2));
    }

    @Test
    void returnsPendingResponseWhenReservationSucceeds() {
        UUID eventId = UUID.randomUUID();
        UUID tierId = UUID.randomUUID();
        CreateBookingRequest req = new CreateBookingRequest(
                "user-1", eventId, tierId, "CONCERT", 3, new BigDecimal("150000")
        );
        when(bookingRepository.findByIdempotencyKey("key-4")).thenReturn(Optional.empty());
        when(redisService.allowRequest("user-1")).thenReturn(true);
        when(redisService.reserveStock(eq(eventId), eq(tierId), any(), eq(3))).thenReturn(7L);

        BookingResponse response = bookingService.reserve("key-4", req);

        assertThat(response.status()).isEqualTo("PENDING");
        assertThat(response.totalAmount()).isEqualByComparingTo("450000.00");
        verify(eventProducer).publishReserved(any());
    }
}
