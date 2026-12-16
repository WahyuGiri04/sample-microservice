package com.pulsetix.catalog.service;

import com.pulsetix.catalog.cache.CatalogCacheService;
import com.pulsetix.catalog.domain.EventEntity;
import com.pulsetix.catalog.domain.TicketTierEntity;
import com.pulsetix.catalog.dto.CatalogSummaryResponse;
import com.pulsetix.catalog.dto.CreateEventRequest;
import com.pulsetix.catalog.dto.EventResponse;
import com.pulsetix.catalog.search.EventDocument;
import com.pulsetix.catalog.search.EventSearchService;
import com.pulsetix.catalog.repository.EventRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class EventCatalogService {

    private final EventRepository eventRepository;
    private final CatalogStreamAggregator aggregator;
    private final CatalogCacheService cacheService;
    private final EventSearchService searchService;

    @Transactional
    public EventResponse createEvent(CreateEventRequest request) {
        EventEntity entity = new EventEntity();
        entity.setTitle(request.title());
        entity.setDescription(request.description());
        entity.setVenue(request.venue());
        entity.setCategory(request.category());
        entity.setEventDate(request.eventDate());
        entity.setFlashSale(request.flashSale());
        entity.setFlashSaleDiscountPercent(request.flashSale() ? request.flashSaleDiscountPercent() : 0);

        for (CreateEventRequest.CreateTierRequest tierReq : request.tiers()) {
            TicketTierEntity tier = new TicketTierEntity();
            tier.setName(tierReq.name());
            tier.setPrice(tierReq.price());
            tier.setTotalQuota(tierReq.totalQuota());
            tier.setAvailableQuota(tierReq.totalQuota());
            entity.addTier(tier);
        }

        EventEntity saved = eventRepository.save(entity);
        EventResponse response = aggregator.toEventResponse(saved);

        // Sync stock to Redis and index document in Elasticsearch
        // shortcut: direct sync after save; upgrade to transactional outbox if strict PG-ES consistency is required
        response.tiers().forEach(tier ->
                cacheService.initializeTierStock(response.id(), tier.id(), tier.availableQuota()));
        cacheService.putEvent(response);
        searchService.index(response);

        return response;
    }

    @Transactional(readOnly = true)
    public EventResponse getEvent(UUID eventId) {
        return cacheService.getEvent(eventId).orElseGet(() -> {
            EventEntity entity = eventRepository.findWithTiersById(eventId)
                    .orElseThrow(() -> new NoSuchElementException("Event not found: " + eventId));
            EventResponse response = aggregator.toEventResponse(entity);
            cacheService.putEvent(response);
            return response;
        });
    }

    @Transactional(readOnly = true)
    public List<EventResponse> listEvents() {
        return eventRepository.findAllByOrderByEventDateAsc().stream()
                .map(aggregator::toEventResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public CatalogSummaryResponse getSummary() {
        return aggregator.summarize(listEvents());
    }

    public List<EventDocument> searchEvents(String keyword, String category, BigDecimal minPrice, BigDecimal maxPrice) {
        return searchService.search(keyword, category, minPrice, maxPrice);
    }

    @Transactional
    public void deleteEvent(UUID eventId) {
        if (!eventRepository.existsById(eventId)) {
            throw new NoSuchElementException("Event not found: " + eventId);
        }
        eventRepository.deleteById(eventId);
        cacheService.evictEvent(eventId);
        searchService.delete(eventId.toString());
    }
}
