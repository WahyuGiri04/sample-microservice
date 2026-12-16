package com.pulsetix.catalog.pricing;

import java.math.BigDecimal;

public interface TicketPricingStrategy {

    BigDecimal calculateEffectivePrice(BigDecimal basePrice, int discountPercent);
}
