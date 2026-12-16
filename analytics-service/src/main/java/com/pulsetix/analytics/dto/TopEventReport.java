package com.pulsetix.analytics.dto;

import java.math.BigDecimal;
import java.util.UUID;

public record TopEventReport(
        UUID eventId,
        String title,
        String category,
        long ticketsSold,
        BigDecimal totalRevenue,
        int categoryRank,
        BigDecimal categoryRevenueSharePercent
) {
}
