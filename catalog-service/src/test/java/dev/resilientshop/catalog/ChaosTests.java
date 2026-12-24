package dev.resilientshop.catalog;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.client.RestTestClient;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("chaos-monkey")
class ChaosTests {

    @Autowired
    MockMvc mockMvc;

    private void assaults(RestTestClient client, String json) {
        client.post().uri("/actuator/chaosmonkey/assaults")
                .contentType(MediaType.APPLICATION_JSON)
                .body(json).exchange().expectStatus().is2xxSuccessful();
    }

    private long millisForOneProduct(RestTestClient client) {
        long start = System.nanoTime();
        client.get().uri("/api/products/A1").exchange().expectStatus().isOk();
        return (System.nanoTime() - start) / 1_000_000;
    }

    @Test
    void latencyCanBeSwitchedOnAndOffAtRuntime() {
        var client = RestTestClient.bindTo(mockMvc).build();
        assaults(client, """
                {"level":1,"latencyActive":true,
                 "latencyRangeStart":300,"latencyRangeEnd":400}""");
        assertThat(millisForOneProduct(client)).isGreaterThanOrEqualTo(300);

        assaults(client, "{\"latencyActive\":false}");
        assertThat(millisForOneProduct(client)).isLessThan(300);
    }
}
