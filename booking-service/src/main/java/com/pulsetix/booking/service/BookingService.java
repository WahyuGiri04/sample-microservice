package com.pulsetix.booking.service;

import com.pulsetix.booking.domain.BookingEntity;
import com.pulsetix.booking.dto.BookingResponse;
import com.pulsetix.booking.dto.CreateBookingRequest;
import com.pulsetix.booking.messaging.BookingEventProducer;
import com.pulsetix.booking.redis.BookingRedisService;
import com.pulsetix.booking.repository.BookingRepository;
import com.pulsetix.booking.web.OutOfStockException;
import com.pulsetix.booking.web.RateLimitExceededException;
import com.pulsetix.common.event.TicketReservedEvent;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Optional;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class BookingService {

    private final BookingRepository bookingRepository;
    private final BookingRedisService redisService;
    private final BookingEventProducer eventProducer;

    public BookingResponse reserve(String idempotencyKey, CreateBookingRequest request) {
        Optional<BookingEntity> existing = bookingRepository.findByIdempotencyKey(idempotencyKey);
        if (existing.isPresent()) {
            return toResponse(existing.get());
        }

        if (!redisService.allowRequest(request.userId())) {
            throw new RateLimitExceededException("Rate limit exceeded for user " + request.userId());
        }

        UUID bookingId = UUID.randomUUID();
        long remaining = redisService.reserveStock(request.eventId(), request.tierId(), bookingId, request.quantity());
        if (remaining == -2L) {
            throw new OutOfStockException("Stock not initialized for tier " + request.tierId());
        }
        if (remaining < 0L) {
            throw new OutOfStockException("Insufficient stock for tier " + request.tierId());
        }

        BigDecimal totalAmount = request.unitPrice()
                .multiply(BigDecimal.valueOf(request.quantity()))
                .setScale(2, RoundingMode.HALF_UP);
        Instant reservedAt = Instant.now();

        TicketReservedEvent event = new TicketReservedEvent(
                bookingId,
                idempotencyKey,
                request.userId(),
                request.eventId(),
                request.tierId(),
                request.eventCategory(),
                request.quantity(),
                request.unitPrice(),
                totalAmount,
                reservedAt
        );

        try {
            eventProducer.publishReserved(event);
        } catch (RuntimeException ex) {
            redisService.rollbackStock(request.eventId(), request.tierId(), bookingId, request.quantity());
            throw ex;
        }

        return new BookingResponse(
                bookingId,
                idempotencyKey,
                request.userId(),
                request.eventId(),
                request.tierId(),
                request.quantity(),
                totalAmount,
                "PENDING",
                null,
                reservedAt
        );
    }

    @Transactional(readOnly = true)
    public BookingResponse getBooking(UUID bookingId) {
        BookingEntity entity = bookingRepository.findById(bookingId)
                .orElseThrow(() -> new NoSuchElementException("Booking not found: " + bookingId));
        return toResponse(entity);
    }

    @Transactional(readOnly = true)
    public List<BookingResponse> getUserBookings(String userId) {
        return bookingRepository.findByUserIdOrderByCreatedAtDesc(userId).stream()
                .map(this::toResponse)
                .toList();
    }

    private BookingResponse toResponse(BookingEntity entity) {
        return new BookingResponse(
                entity.getId(),
                entity.getIdempotencyKey(),
                entity.getUserId(),
                entity.getEventId(),
                entity.getTierId(),
                entity.getQuantity(),
                entity.getTotalAmount(),
                entity.getStatus(),
                entity.getFailureReason(),
                entity.getCreatedAt()
        );
    }
}
