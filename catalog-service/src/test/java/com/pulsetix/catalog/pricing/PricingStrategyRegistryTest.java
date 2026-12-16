package com.pulsetix.catalog.pricing;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class PricingStrategyRegistryTest {

    private final PricingStrategyRegistry registry = new PricingStrategyRegistry(Map.of(
            "REGULAR", new RegularPricingStrategy(),
            "FLASH_SALE", new FlashSalePricingStrategy()
    ));

    @Test
    void regularPricingIgnoresDiscount() {
        BigDecimal price = registry.resolvePrice(false, new BigDecimal("250000"), 30);
        assertThat(price).isEqualByComparingTo("250000.00");
    }

    @Test
    void flashSaleAppliesDiscountAndClampsAtNinetyPercent() {
        BigDecimal discounted = registry.resolvePrice(true, new BigDecimal("200000"), 25);
        BigDecimal clamped = registry.resolvePrice(true, new BigDecimal("200000"), 99);

        assertThat(discounted).isEqualByComparingTo("150000.00");
        assertThat(clamped).isEqualByComparingTo("20000.00");
    }
}
