package com.pulsetix.analytics.dto;

import java.math.BigDecimal;
import java.time.Instant;

public record LiveSalesWindow(
        String eventId,
        long ticketsSold,
        BigDecimal revenue,
        long orderCount,
        Instant windowStart,
        Instant windowEnd
) {
    public static LiveSalesWindow empty(String eventId) {
        return new LiveSalesWindow(eventId, 0L, BigDecimal.ZERO, 0L, null, null);
    }

    public LiveSalesWindow add(int quantity, BigDecimal amount) {
        return new LiveSalesWindow(
                this.eventId,
                this.ticketsSold + quantity,
                this.revenue.add(amount),
                this.orderCount + 1,
                this.windowStart,
                this.windowEnd
        );
    }

    public LiveSalesWindow withWindow(Instant start, Instant end) {
        return new LiveSalesWindow(
                this.eventId,
                this.ticketsSold,
                this.revenue,
                this.orderCount,
                start,
                end
        );
    }
}
