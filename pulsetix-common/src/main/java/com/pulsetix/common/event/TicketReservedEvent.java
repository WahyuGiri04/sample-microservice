package com.pulsetix.common.event;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record TicketReservedEvent(
        UUID bookingId,
        String idempotencyKey,
        String userId,
        UUID eventId,
        UUID tierId,
        String eventCategory,
        int quantity,
        BigDecimal unitPrice,
        BigDecimal totalAmount,
        Instant reservedAt
) {
}
