package com.pulsetix.catalog.service;

import com.pulsetix.catalog.dto.CatalogSummaryResponse;
import com.pulsetix.catalog.dto.EventResponse;
import com.pulsetix.catalog.pricing.FlashSalePricingStrategy;
import com.pulsetix.catalog.pricing.PricingStrategyRegistry;
import com.pulsetix.catalog.pricing.RegularPricingStrategy;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class CatalogStreamAggregatorTest {

    private final CatalogStreamAggregator aggregator = new CatalogStreamAggregator(
            new PricingStrategyRegistry(Map.of(
                    "REGULAR", new RegularPricingStrategy(),
                    "FLASH_SALE", new FlashSalePricingStrategy()
            ))
    );

    @Test
    void summarizesEventsAcrossCategoriesWithTeeingAndGrouping() {
        EventResponse music = new EventResponse(
                UUID.randomUUID(), "Pulse Fest", "Live", "GBK", "CONCERT",
                Instant.now().plusSeconds(86400), true, 20, "PUBLISHED",
                List.of(
                        new EventResponse.TierResponse(UUID.randomUUID(), "GA", new BigDecimal("100"), new BigDecimal("80"), 100, 40),
                        new EventResponse.TierResponse(UUID.randomUUID(), "VIP", new BigDecimal("500"), new BigDecimal("400"), 20, 10)
                )
        );
        EventResponse tech = new EventResponse(
                UUID.randomUUID(), "Java Conf", "Talks", "ICE", "CONFERENCE",
                Instant.now().plusSeconds(172800), false, 0, "PUBLISHED",
                List.of(
                        new EventResponse.TierResponse(UUID.randomUUID(), "Pass", new BigDecimal("150"), new BigDecimal("150"), 50, 25)
                )
        );

        CatalogSummaryResponse summary = aggregator.summarize(List.of(music, tech));

        assertThat(summary.totalEvents()).isEqualTo(2);
        assertThat(summary.totalAvailableTickets()).isEqualTo(75);
        assertThat(summary.lowestTicketPrice()).isEqualByComparingTo("80");
        assertThat(summary.highestTicketPrice()).isEqualByComparingTo("400");
        assertThat(summary.byCategory().get("CONCERT").availableTickets()).isEqualTo(50);
        assertThat(summary.byCategory().get("CONFERENCE").minEffectivePrice()).isEqualByComparingTo("150");
    }
}
