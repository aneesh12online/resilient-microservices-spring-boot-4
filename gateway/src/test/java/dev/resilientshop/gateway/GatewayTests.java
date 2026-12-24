package dev.resilientshop.gateway;

import static com.github.tomakehurst.wiremock.client.WireMock.*;
import static org.assertj.core.api.Assertions.assertThat;

import com.github.tomakehurst.wiremock.WireMockServer;
import com.github.tomakehurst.wiremock.core.WireMockConfiguration;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.client.RestTestClient;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class GatewayTests {

    static final WireMockServer CATALOG =
            new WireMockServer(WireMockConfiguration.options().dynamicPort());

    static {
        CATALOG.start();
    }

    @DynamicPropertySource
    static void url(DynamicPropertyRegistry registry) {
        registry.add("shop.catalog.url", CATALOG::baseUrl);
    }

    @LocalServerPort
    int port;

    @BeforeEach
    void reset() {
        CATALOG.resetAll();
    }

    private RestTestClient client() {
        return RestTestClient.bindToServer().baseUrl("http://localhost:" + port).build();
    }

    @Test
    void aBrokenCatalogGetsTheFallback() {
        CATALOG.stubFor(get("/api/products/A1").willReturn(serviceUnavailable()));

        var result = client().get().uri("/api/products/A1").exchange()
                .returnResult(String.class);

        assertThat(result.getStatus().value()).isEqualTo(503);
        assertThat(result.getResponseBody()).contains("unavailable");
        assertThat(CATALOG.getAllServeEvents()).isNotEmpty();
    }

    @Test
    void aHealthyCatalogIsPassedThrough() {
        CATALOG.stubFor(get("/api/products/A1").willReturn(okJson("{\"sku\":\"A1\"}")));

        client().get().uri("/api/products/A1").exchange().expectStatus().isOk();
    }
}
