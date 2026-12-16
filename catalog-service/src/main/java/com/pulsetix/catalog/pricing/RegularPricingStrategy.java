package com.pulsetix.catalog.pricing;

import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;

@Component("REGULAR")
public class RegularPricingStrategy implements TicketPricingStrategy {

    @Override
    public BigDecimal calculateEffectivePrice(BigDecimal basePrice, int discountPercent) {
        return basePrice.setScale(2, RoundingMode.HALF_UP);
    }
}
