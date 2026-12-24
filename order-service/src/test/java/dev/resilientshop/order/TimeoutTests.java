package dev.resilientshop.order;

import static com.github.tomakehurst.wiremock.client.WireMock.*;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dev.resilientshop.order.catalog.CatalogApi;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;

class TimeoutTests extends Stubs {

    @Autowired
    CatalogApi catalog;

    @Autowired
    RestClient paymentRestClient;

    @Test
    void slowResponseIsCutOffByTheReadTimeout() {
        SERVER.stubFor(get(urlPathMatching("/api/products/.*"))
                .willReturn(ok().withFixedDelay(3000)));
        long start = System.nanoTime();

        assertThatThrownBy(() -> catalog.product("A1"))
                .isInstanceOf(ResourceAccessException.class);

        assertThat(Duration.ofNanos(System.nanoTime() - start))
                .isLessThan(Duration.ofMillis(1500));
    }

    @Test
    void waitingForAPooledConnectionHasItsOwnLimit() throws Exception {
        SERVER.stubFor(get("/slow").willReturn(ok().withFixedDelay(700)));
        List<Future<String>> calls = new ArrayList<>();
        // the pool holds 20 connections; send 30 calls
        try (var executor = Executors.newVirtualThreadPerTaskExecutor()) {
            for (int i = 0; i < 30; i++) {
                calls.add(executor.submit(() -> paymentRestClient.get()
                        .uri("/slow").retrieve().body(String.class)));
            }
        }
        long failed = calls.stream()
                .filter(f -> f.state() == Future.State.FAILED)
                .count();
        assertThat(failed).isBetween(1L, 29L);
    }
}
