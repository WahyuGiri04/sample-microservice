package com.pulsetix.gateway.filter;

import org.junit.jupiter.api.Test;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;
import reactor.core.publisher.Mono;

import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;

class CorrelationIdFilterTest {

    private final CorrelationIdFilter filter = new CorrelationIdFilter();

    @Test
    void generatesCorrelationIdWhenMissing() {
        MockServerWebExchange exchange = MockServerWebExchange.from(MockServerHttpRequest.get("/api/v1/events"));
        AtomicReference<String> forwardedHeader = new AtomicReference<>();
        GatewayFilterChain chain = ex -> {
            forwardedHeader.set(ex.getRequest().getHeaders().getFirst(CorrelationIdFilter.HEADER));
            return Mono.empty();
        };

        filter.filter(exchange, chain).block();

        assertThat(forwardedHeader.get()).isNotBlank();
        assertThat(exchange.getResponse().getHeaders().getFirst(CorrelationIdFilter.HEADER))
                .isEqualTo(forwardedHeader.get());
    }

    @Test
    void preservesExistingCorrelationId() {
        MockServerWebExchange exchange = MockServerWebExchange.from(
                MockServerHttpRequest.get("/api/v1/events").header(CorrelationIdFilter.HEADER, "req-123")
        );
        AtomicReference<String> forwardedHeader = new AtomicReference<>();
        GatewayFilterChain chain = ex -> {
            forwardedHeader.set(ex.getRequest().getHeaders().getFirst(CorrelationIdFilter.HEADER));
            return Mono.empty();
        };

        filter.filter(exchange, chain).block();

        assertThat(forwardedHeader.get()).isEqualTo("req-123");
    }
}
