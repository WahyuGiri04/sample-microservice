package com.pulsetix.catalog.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Future;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public record CreateEventRequest(
        @NotBlank String title,
        String description,
        @NotBlank String venue,
        @NotBlank String category,
        @NotNull @Future Instant eventDate,
        boolean flashSale,
        @Min(0) @Max(90) int flashSaleDiscountPercent,
        @NotEmpty @Valid List<CreateTierRequest> tiers
) {
    public record CreateTierRequest(
            @NotBlank String name,
            @NotNull @DecimalMin("0.00") BigDecimal price,
            @Min(1) int totalQuota
    ) {
    }
}
