package com.pulsetix.catalog.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record EventResponse(
        UUID id,
        String title,
        String description,
        String venue,
        String category,
        Instant eventDate,
        boolean flashSale,
        int flashSaleDiscountPercent,
        String status,
        List<TierResponse> tiers
) {
    public record TierResponse(
            UUID id,
            String name,
            BigDecimal basePrice,
            BigDecimal effectivePrice,
            int totalQuota,
            int availableQuota
    ) {
    }
}
