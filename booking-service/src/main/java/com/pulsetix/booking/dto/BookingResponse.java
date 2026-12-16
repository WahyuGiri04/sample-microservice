package com.pulsetix.booking.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record BookingResponse(
        UUID bookingId,
        String idempotencyKey,
        String userId,
        UUID eventId,
        UUID tierId,
        int quantity,
        BigDecimal totalAmount,
        String status,
        String failureReason,
        Instant createdAt
) {
}
