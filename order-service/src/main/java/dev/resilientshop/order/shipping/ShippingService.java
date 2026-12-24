package dev.resilientshop.order.shipping;

import org.springframework.cloud.client.circuitbreaker.CircuitBreakerFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

@Service
public class ShippingService {

    private final RestClient client;
    private final CircuitBreakerFactory<?, ?> breakers;

    public ShippingService(RestClient shippingRestClient,
            CircuitBreakerFactory<?, ?> breakers) {
        this.client = shippingRestClient;
        this.breakers = breakers;
    }

    public String estimate(String postcode) {
        return breakers.create("shipping").run(
                () -> client.get().uri("/api/shipping/{p}", postcode)
                        .retrieve().body(String.class),
                failure -> "{\"estimate\":\"to follow\"}");
    }
}
