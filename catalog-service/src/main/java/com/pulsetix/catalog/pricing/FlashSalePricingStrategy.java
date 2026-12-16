package com.pulsetix.catalog.pricing;

import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;

@Component("FLASH_SALE")
public class FlashSalePricingStrategy implements TicketPricingStrategy {

    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);

    @Override
    public BigDecimal calculateEffectivePrice(BigDecimal basePrice, int discountPercent) {
        int clamped = Math.max(0, Math.min(90, discountPercent));
        BigDecimal multiplier = HUNDRED.subtract(BigDecimal.valueOf(clamped))
                .divide(HUNDRED, 4, RoundingMode.HALF_UP);
        return basePrice.multiply(multiplier).setScale(2, RoundingMode.HALF_UP);
    }
}
