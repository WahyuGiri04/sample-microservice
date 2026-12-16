package com.pulsetix.common.event;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record TicketIssuedEvent(
        UUID bookingId,
        String userId,
        UUID eventId,
        UUID tierId,
        String eventCategory,
        int quantity,
        BigDecimal totalAmount,
        Instant issuedAt
) {
}
