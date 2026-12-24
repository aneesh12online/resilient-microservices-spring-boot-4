package dev.resilientshop.order.inventory;

import io.github.resilience4j.bulkhead.annotation.Bulkhead;
import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import io.github.resilience4j.retry.annotation.Retry;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

@Component
public class InventoryClient {

    private final RestClient client;
    private final Map<String, Stock> lastKnown = new ConcurrentHashMap<>();

    public InventoryClient(RestClient inventoryRestClient) {
        this.client = inventoryRestClient;
    }

    @Retry(name = "inventory", fallbackMethod = "lastKnownStock")
    @CircuitBreaker(name = "inventory")
    @Bulkhead(name = "inventory")
    public Stock stock(String sku) {
        Stock fresh = client.get()
                .uri("/api/stock/{sku}", sku)
                .retrieve()
                .body(Stock.class);
        lastKnown.put(sku, fresh);
        return fresh;
    }

    /** Runs after retries, breaker and bulkhead have all given up. */
    private Stock lastKnownStock(String sku, Throwable failure) {
        Stock cached = lastKnown.get(sku);
        return cached == null ? Stock.unknown(sku)
                : new Stock(sku, cached.available(), true);
    }
}
