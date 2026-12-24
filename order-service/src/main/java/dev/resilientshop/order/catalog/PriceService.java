package dev.resilientshop.order.catalog;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClientException;

/** Serves a recent price when the catalog cannot answer. */
@Service
public class PriceService {

    static final Duration MAX_AGE = Duration.ofMinutes(5);

    private record Cached(Product product, Instant at) {
    }

    private final CatalogApi catalog;
    private final Clock clock;
    private final Map<String, Cached> cache = new ConcurrentHashMap<>();

    @org.springframework.beans.factory.annotation.Autowired
    public PriceService(CatalogApi catalog) {
        this(catalog, Clock.systemUTC());
    }

    PriceService(CatalogApi catalog, Clock clock) {
        this.catalog = catalog;
        this.clock = clock;
    }

    public Product price(String sku) {
        try {
            Product fresh = catalog.product(sku);
            cache.put(sku, new Cached(fresh, clock.instant()));
            return fresh;
        } catch (RestClientException failure) {
            Cached cached = cache.get(sku);
            if (cached != null
                    && Duration.between(cached.at(), clock.instant()).compareTo(MAX_AGE) <= 0) {
                return cached.product();
            }
            throw failure;
        }
    }
}
