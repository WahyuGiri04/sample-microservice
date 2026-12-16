package com.pulsetix.common.event;

import java.time.Instant;
import java.util.UUID;

public record TicketFailedEvent(
        UUID bookingId,
        String idempotencyKey,
        UUID eventId,
        UUID tierId,
        int quantity,
        String reason,
        Instant failedAt
) {
}
