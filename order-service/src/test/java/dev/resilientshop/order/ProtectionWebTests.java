package dev.resilientshop.order;

import static com.github.tomakehurst.wiremock.client.WireMock.*;
import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.client.RestTestClient;

@AutoConfigureMockMvc
@TestPropertySource(properties = {
        "resilience4j.ratelimiter.instances.orders.limit-for-period=3",
        "resilience4j.ratelimiter.instances.orders.limit-refresh-period=1h"})
class ProtectionWebTests extends Stubs {

    @Autowired
    MockMvc mockMvc;

    private RestTestClient.ResponseSpec order(String key) {
        SERVER.stubFor(get("/api/products/A1").willReturn(okJson(
                "{\"sku\":\"A1\",\"name\":\"Pen\",\"price\":2.50}")));
        SERVER.stubFor(get("/api/stock/A1").willReturn(okJson(
                "{\"sku\":\"A1\",\"available\":9,\"stale\":false}")));
        SERVER.stubFor(post("/api/payments").willReturn(okJson(
                "{\"paymentId\":\"p-9\",\"status\":\"PAID\"}")));
        return RestTestClient.bindTo(mockMvc).build().post().uri("/orders")
                .contentType(MediaType.APPLICATION_JSON)
                .header("Idempotency-Key", key)
                .body("{\"sku\":\"A1\",\"quantity\":2}")
                .exchange();
    }

    @Test
    void theRateLimiterAnswers429WithRetryAfter() {
        List<Integer> statuses = new ArrayList<>();
        for (int i = 0; i < 4; i++) {
            var result = order("k" + i).returnResult(String.class);
            statuses.add(result.getStatus().value());
            if (i == 3) {
                assertThat(result.getResponseHeaders().getFirst("Retry-After"))
                        .isEqualTo("1");
            }
        }
        assertThat(statuses).containsExactly(200, 200, 200, 429);
    }
}
