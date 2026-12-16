package com.pulsetix.catalog.web;

import com.pulsetix.catalog.dto.CatalogSummaryResponse;
import com.pulsetix.catalog.dto.CreateEventRequest;
import com.pulsetix.catalog.dto.EventResponse;
import com.pulsetix.catalog.search.EventDocument;
import com.pulsetix.catalog.service.EventCatalogService;
import com.pulsetix.common.api.ApiResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/events")
@RequiredArgsConstructor
public class EventController {

    private final EventCatalogService catalogService;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<EventResponse> create(@Valid @RequestBody CreateEventRequest request) {
        return ApiResponse.ok("Event created", catalogService.createEvent(request));
    }

    @GetMapping
    public ApiResponse<List<EventResponse>> list() {
        return ApiResponse.ok(catalogService.listEvents());
    }

    @GetMapping("/{eventId}")
    public ApiResponse<EventResponse> getById(@PathVariable UUID eventId) {
        return ApiResponse.ok(catalogService.getEvent(eventId));
    }

    @GetMapping("/summary")
    public ApiResponse<CatalogSummaryResponse> summary() {
        return ApiResponse.ok(catalogService.getSummary());
    }

    @GetMapping("/search")
    public ApiResponse<List<EventDocument>> search(
            @RequestParam(required = false) String q,
            @RequestParam(required = false) String category,
            @RequestParam(required = false) BigDecimal minPrice,
            @RequestParam(required = false) BigDecimal maxPrice
    ) {
        return ApiResponse.ok(catalogService.searchEvents(q, category, minPrice, maxPrice));
    }

    @DeleteMapping("/{eventId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable UUID eventId) {
        catalogService.deleteEvent(eventId);
    }
}
