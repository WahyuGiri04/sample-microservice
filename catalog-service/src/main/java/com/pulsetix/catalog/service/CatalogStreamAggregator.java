package com.pulsetix.catalog.service;

import com.pulsetix.catalog.domain.EventEntity;
import com.pulsetix.catalog.dto.CatalogSummaryResponse;
import com.pulsetix.catalog.dto.EventResponse;
import com.pulsetix.catalog.pricing.PricingStrategyRegistry;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Component
@RequiredArgsConstructor
public class CatalogStreamAggregator {

    private final PricingStrategyRegistry pricingRegistry;

    public EventResponse toEventResponse(EventEntity entity) {
        List<EventResponse.TierResponse> tiers = entity.getTiers().stream()
                .sorted(Comparator.comparing(t -> t.getPrice()))
                .map(tier -> new EventResponse.TierResponse(
                        tier.getId(),
                        tier.getName(),
                        tier.getPrice(),
                        pricingRegistry.resolvePrice(
                                entity.isFlashSale(),
                                tier.getPrice(),
                                entity.getFlashSaleDiscountPercent()
                        ),
                        tier.getTotalQuota(),
                        tier.getAvailableQuota()
                ))
                .toList();

        return new EventResponse(
                entity.getId(),
                entity.getTitle(),
                entity.getDescription(),
                entity.getVenue(),
                entity.getCategory(),
                entity.getEventDate(),
                entity.isFlashSale(),
                entity.getFlashSaleDiscountPercent(),
                entity.getStatus(),
                tiers
        );
    }

    public CatalogSummaryResponse summarize(List<EventResponse> events) {
        List<EventResponse.TierResponse> allTiers = events.stream()
                .flatMap(event -> event.tiers().stream())
                .toList();

        BigDecimal[] minMax = allTiers.stream()
                .map(EventResponse.TierResponse::effectivePrice)
                .collect(Collectors.teeing(
                        Collectors.minBy(BigDecimal::compareTo),
                        Collectors.maxBy(BigDecimal::compareTo),
                        (min, max) -> new BigDecimal[]{
                                min.orElse(BigDecimal.ZERO),
                                max.orElse(BigDecimal.ZERO)
                        }
                ));

        int totalAvailable = allTiers.stream()
                .mapToInt(EventResponse.TierResponse::availableQuota)
                .sum();

        Map<String, CatalogSummaryResponse.CategoryBreakdown> byCategory = events.stream()
                .collect(Collectors.groupingBy(
                        EventResponse::category,
                        LinkedHashMap::new,
                        Collectors.collectingAndThen(Collectors.toList(), group -> {
                            int available = group.stream()
                                    .flatMap(e -> e.tiers().stream())
                                    .mapToInt(EventResponse.TierResponse::availableQuota)
                                    .sum();
                            BigDecimal minPrice = group.stream()
                                    .flatMap(e -> e.tiers().stream())
                                    .map(EventResponse.TierResponse::effectivePrice)
                                    .min(BigDecimal::compareTo)
                                    .orElse(BigDecimal.ZERO);
                            return new CatalogSummaryResponse.CategoryBreakdown(group.size(), available, minPrice);
                        })
                ));

        return new CatalogSummaryResponse(
                events.size(),
                totalAvailable,
                minMax[0],
                minMax[1],
                byCategory
        );
    }
}
