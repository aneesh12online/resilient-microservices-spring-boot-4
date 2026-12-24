package dev.resilientshop.order.reactive;

import dev.resilientshop.order.config.ShopProperties;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import io.github.resilience4j.reactor.circuitbreaker.operator.CircuitBreakerOperator;
import io.github.resilience4j.reactor.timelimiter.TimeLimiterOperator;
import io.github.resilience4j.timelimiter.TimeLimiter;
import java.time.Duration;
import org.springframework.resilience.annotation.Retryable;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.reactive.function.client.WebClientRequestException;
import org.springframework.web.reactive.function.client.WebClientResponseException;
import reactor.core.publisher.Mono;

@Component
public class ReactiveStockClient {

    private final WebClient client;
    private final CircuitBreakerRegistry breakers;
    private final TimeLimiter limiter = TimeLimiter.of(Duration.ofMillis(300));

    public ReactiveStockClient(WebClient.Builder builder, ShopProperties shop,
            CircuitBreakerRegistry breakers) {
        this.client = builder.baseUrl(shop.inventory().url()).build();
        this.breakers = breakers;
    }

    /** On a Mono, @Retryable retries the whole pipeline. */
    @Retryable(includes = {WebClientRequestException.class,
            WebClientResponseException.InternalServerError.class},
            maxRetries = 2, delay = 20)
    public Mono<String> retried(String sku) {
        return get(sku);
    }

    /** A time limit and a circuit breaker, applied with Reactor operators. */
    public Mono<String> guarded(String sku) {
        return get(sku)
                .transformDeferred(TimeLimiterOperator.of(limiter))
                .transformDeferred(CircuitBreakerOperator.of(
                        breakers.circuitBreaker("reactive-stock")))
                .onErrorReturn("{\"available\":null}");
    }

    private Mono<String> get(String sku) {
        return client.get().uri("/api/stock/{sku}", sku)
                .retrieve()
                .bodyToMono(String.class);
    }
}
