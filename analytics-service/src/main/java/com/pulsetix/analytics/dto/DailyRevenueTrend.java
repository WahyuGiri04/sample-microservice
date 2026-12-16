package com.pulsetix.analytics.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

public record DailyRevenueTrend(
        LocalDate salesDay,
        long totalOrders,
        long ticketsSold,
        BigDecimal dailyRevenue,
        BigDecimal cumulativeRevenue,
        BigDecimal previousDayRevenue,
        BigDecimal dayOverDayGrowthPercent
) {
}
