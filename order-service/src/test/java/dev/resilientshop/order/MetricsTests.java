package dev.resilientshop.order;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.client.RestTestClient;

@AutoConfigureMockMvc
@org.springframework.test.context.TestPropertySource(properties = {
        "management.defaults.metrics.export.enabled=true",
        "management.prometheus.metrics.export.enabled=true"})
class MetricsTests extends Stubs {

    @Autowired
    MockMvc mockMvc;

    @Test
    void breakerStateIsExportedAndShownInHealth() {
        breakers.circuitBreaker("inventory");
        var client = RestTestClient.bindTo(mockMvc).build();

        String metrics = client.get().uri("/actuator/prometheus").exchange()
                .returnResult(String.class).getResponseBody();
        String health = client.get().uri("/actuator/health").exchange()
                .returnResult(String.class).getResponseBody();

        assertThat(metrics).contains("resilience4j_circuitbreaker_state")
                .contains("resilience4j_bulkhead_available_concurrent_calls");
        assertThat(health).contains("circuitBreakers");
    }
}
