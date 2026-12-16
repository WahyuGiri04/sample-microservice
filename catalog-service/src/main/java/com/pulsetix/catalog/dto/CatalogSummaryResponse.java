package com.pulsetix.catalog.dto;

import java.math.BigDecimal;
import java.util.Map;

public record CatalogSummaryResponse(
        long totalEvents,
        int totalAvailableTickets,
        BigDecimal lowestTicketPrice,
        BigDecimal highestTicketPrice,
        Map<String, CategoryBreakdown> byCategory
) {
    public record CategoryBreakdown(
            long eventCount,
            int availableTickets,
            BigDecimal minEffectivePrice
    ) {
    }
}
