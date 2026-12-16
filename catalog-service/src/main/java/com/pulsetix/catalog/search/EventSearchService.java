package com.pulsetix.catalog.search;

import co.elastic.clients.elasticsearch._types.query_dsl.BoolQuery;
import co.elastic.clients.elasticsearch._types.query_dsl.Query;
import com.pulsetix.catalog.dto.EventResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.data.elasticsearch.client.elc.NativeQuery;
import org.springframework.data.elasticsearch.core.ElasticsearchOperations;
import org.springframework.data.elasticsearch.core.SearchHit;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.util.List;

@Service
@RequiredArgsConstructor
public class EventSearchService {

    private final EventSearchRepository searchRepository;
    private final ElasticsearchOperations elasticsearchOperations;

    public void index(EventResponse event) {
        BigDecimal minPrice = event.tiers().stream()
                .map(EventResponse.TierResponse::effectivePrice)
                .min(BigDecimal::compareTo)
                .orElse(BigDecimal.ZERO);
        BigDecimal maxPrice = event.tiers().stream()
                .map(EventResponse.TierResponse::effectivePrice)
                .max(BigDecimal::compareTo)
                .orElse(BigDecimal.ZERO);
        int availableQuota = event.tiers().stream()
                .mapToInt(EventResponse.TierResponse::availableQuota)
                .sum();

        EventDocument doc = new EventDocument(
                event.id().toString(),
                event.title(),
                event.description(),
                event.venue(),
                event.category(),
                event.eventDate(),
                event.flashSale(),
                minPrice,
                maxPrice,
                availableQuota
        );
        searchRepository.save(doc);
    }

    public void delete(String eventId) {
        searchRepository.deleteById(eventId);
    }

    public List<EventDocument> search(String keyword, String category, BigDecimal minPrice, BigDecimal maxPrice) {
        BoolQuery.Builder bool = new BoolQuery.Builder();

        if (StringUtils.hasText(keyword)) {
            bool.must(Query.of(q -> q.multiMatch(mm -> mm
                    .query(keyword)
                    .fields("title^2", "venue^1.5", "description", "category")
                    .fuzziness("AUTO")
            )));
        }
        if (StringUtils.hasText(category)) {
            bool.filter(Query.of(q -> q.term(t -> t.field("category").value(category))));
        }
        if (minPrice != null) {
            bool.filter(Query.of(q -> q.range(r -> r.number(nr -> nr.field("maxPrice").gte(minPrice.doubleValue())))));
        }
        if (maxPrice != null) {
            bool.filter(Query.of(q -> q.range(r -> r.number(nr -> nr.field("minPrice").lte(maxPrice.doubleValue())))));
        }

        NativeQuery query = NativeQuery.builder()
                .withQuery(Query.of(q -> q.bool(bool.build())))
                .build();

        return elasticsearchOperations.search(query, EventDocument.class)
                .getSearchHits()
                .stream()
                .map(SearchHit::getContent)
                .toList();
    }
}
