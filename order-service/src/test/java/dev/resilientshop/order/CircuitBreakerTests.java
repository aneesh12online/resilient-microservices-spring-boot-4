package dev.resilientshop.order;

import static com.github.tomakehurst.wiremock.client.WireMock.*;
import static org.assertj.core.api.Assertions.assertThat;

import dev.resilientshop.order.inventory.InventoryClient;
import dev.resilientshop.order.shipping.ShippingService;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class CircuitBreakerTests extends Stubs {

    private static final String STOCK = "{\"sku\":\"A1\",\"available\":7,\"stale\":false}";

    @Autowired
    InventoryClient inventory;

    @Autowired
    ShippingService shipping;

    @Test
    void opensAfterFailuresAndStopsCallingTheDependency() {
        SERVER.stubFor(get("/api/stock/A1").willReturn(serviceUnavailable()));
        CircuitBreaker breaker = breakers.circuitBreaker("inventory");

        for (int i = 0; i < 10; i++) {
            assertThat(inventory.stock("A1").stale()).isTrue();
        }

        assertThat(breaker.getState()).isEqualTo(CircuitBreaker.State.OPEN);
        SERVER.resetRequests();
        inventory.stock("A1");
        SERVER.verify(0, getRequestedFor(urlEqualTo("/api/stock/A1")));
    }

    @Test
    void halfOpenProbesDecideWhetherToClose() {
        CircuitBreaker breaker = breakers.circuitBreaker("inventory");
        breaker.transitionToOpenState();
        breaker.transitionToHalfOpenState();
        SERVER.stubFor(get("/api/stock/A1").willReturn(okJson(STOCK)));

        for (int i = 0; i < 3; i++) {
            inventory.stock("A1");
        }

        assertThat(breaker.getState()).isEqualTo(CircuitBreaker.State.CLOSED);
    }

    @Test
    void retryWrapsTheBreakerSoEveryAttemptIsCounted() {
        SERVER.stubFor(get("/api/stock/A1").willReturn(serviceUnavailable()));
        CircuitBreaker breaker = breakers.circuitBreaker("inventory");

        inventory.stock("A1"); // one call from the application

        assertThat(breaker.getMetrics().getNumberOfFailedCalls()).isEqualTo(3);
    }

    @Test
    void theFallbackRemembersTheLastGoodAnswer() {
        SERVER.stubFor(get("/api/stock/B2").willReturn(okJson(
                "{\"sku\":\"B2\",\"available\":4,\"stale\":false}")));
        inventory.stock("B2");
        SERVER.stubFor(get("/api/stock/B2").willReturn(serviceUnavailable()));

        var answer = inventory.stock("B2");

        assertThat(answer.stale()).isTrue();
        assertThat(answer.available()).isEqualTo(4);
    }

    @Test
    void springCloudCircuitBreakerUsesTheFallback() {
        SERVER.stubFor(get(urlPathMatching("/api/shipping/.*")).willReturn(serverError()));

        assertThat(shipping.estimate("10115")).contains("to follow");
    }
}
