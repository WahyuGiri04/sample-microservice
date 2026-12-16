package com.pulsetix.catalog.pricing;

import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.Map;

@Component
public class PricingStrategyRegistry {

    private final Map<String, TicketPricingStrategy> strategies;

    public PricingStrategyRegistry(Map<String, TicketPricingStrategy> strategies) {
        this.strategies = Map.copyOf(strategies);
    }

    public BigDecimal resolvePrice(boolean flashSale, BigDecimal basePrice, int discountPercent) {
        String key = flashSale ? "FLASH_SALE" : "REGULAR";
        TicketPricingStrategy strategy = strategies.get(key);
        if (strategy == null) {
            throw new IllegalStateException("Pricing strategy not registered: " + key);
        }
        return strategy.calculateEffectivePrice(basePrice, discountPercent);
    }
}
