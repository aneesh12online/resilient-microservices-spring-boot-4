package dev.resilientshop.chaos;

import static com.github.tomakehurst.wiremock.client.WireMock.*;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.github.tomakehurst.wiremock.WireMockServer;
import com.github.tomakehurst.wiremock.core.WireMockConfiguration;
import eu.rekawek.toxiproxy.Proxy;
import eu.rekawek.toxiproxy.ToxiproxyClient;
import eu.rekawek.toxiproxy.model.ToxicDirection;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerConfig;
import java.io.IOException;
import java.net.http.HttpClient;
import java.time.Duration;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.testcontainers.Testcontainers;
import org.testcontainers.toxiproxy.ToxiproxyContainer;

/** A real network between the client and the stub, which we then damage. */
class NetworkChaosTests {

    static final WireMockServer STUB =
            new WireMockServer(WireMockConfiguration.options().dynamicPort());
    static ToxiproxyContainer toxiproxy;
    static Proxy proxy;
    static RestClient client;

    @BeforeAll
    static void start() throws IOException {
        STUB.start();
        Testcontainers.exposeHostPorts(STUB.port());
        toxiproxy = new ToxiproxyContainer("ghcr.io/shopify/toxiproxy:2.12.0")
                .withAccessToHost(true);
        toxiproxy.start();
        var control = new ToxiproxyClient(toxiproxy.getHost(), toxiproxy.getControlPort());
        proxy = control.createProxy("stock", "0.0.0.0:8666",
                "host.testcontainers.internal:" + STUB.port());

        var factory = new JdkClientHttpRequestFactory(HttpClient.newBuilder()
                .version(HttpClient.Version.HTTP_1_1)
                .connectTimeout(Duration.ofMillis(500))
                .build());
        factory.setReadTimeout(Duration.ofSeconds(1));
        client = RestClient.builder()
                .baseUrl("http://" + toxiproxy.getHost() + ":"
                        + toxiproxy.getMappedPort(8666))
                .requestFactory(factory)
                .build();
    }

    @AfterAll
    static void stop() {
        toxiproxy.stop();
        STUB.stop();
    }

    @BeforeEach
    void heal() throws IOException {
        for (var toxic : proxy.toxics().getAll()) {
            toxic.remove();
        }
        proxy.enable();
        STUB.resetAll();
        STUB.stubFor(get("/stock").willReturn(ok("x".repeat(20_000))));
    }

    private String fetch() {
        return client.get().uri("/stock").retrieve().body(String.class);
    }

    @Test
    void healthyNetwork() {
        assertThat(fetch()).hasSize(20_000);
    }

    @Test
    void latencyAboveTheReadTimeout() throws IOException {
        proxy.toxics().latency("slow", ToxicDirection.DOWNSTREAM, 2000);

        assertThatThrownBy(this::fetch).isInstanceOf(ResourceAccessException.class);
    }

    @Test
    void connectionResetByPeer() throws IOException {
        proxy.toxics().resetPeer("reset", ToxicDirection.DOWNSTREAM, 0);

        assertThatThrownBy(this::fetch).isInstanceOf(ResourceAccessException.class);
    }

    @Test
    void theNetworkSwallowsEverything() throws IOException {
        // timeout=0: data stops flowing and the connection stays open
        proxy.toxics().timeout("hole", ToxicDirection.DOWNSTREAM, 0);

        long start = System.nanoTime();
        assertThatThrownBy(this::fetch).isInstanceOf(ResourceAccessException.class);
        assertThat(Duration.ofNanos(System.nanoTime() - start))
                .isLessThan(Duration.ofSeconds(3));
    }

    @Test
    void aBreakerOpensDuringAnOutageAndClosesAfterIt() throws Exception {
        var breaker = CircuitBreaker.of("stock", CircuitBreakerConfig.custom()
                .slidingWindowSize(4)
                .minimumNumberOfCalls(4)
                .waitDurationInOpenState(Duration.ofSeconds(1))
                .permittedNumberOfCallsInHalfOpenState(1)
                .build());
        proxy.disable();
        for (int i = 0; i < 4; i++) {
            assertThatThrownBy(() -> breaker.executeSupplier(this::fetch))
                    .isInstanceOf(ResourceAccessException.class);
        }
        assertThat(breaker.getState()).isEqualTo(CircuitBreaker.State.OPEN);

        proxy.enable();
        Thread.sleep(1100);
        breaker.executeSupplier(this::fetch);

        assertThat(breaker.getState()).isEqualTo(CircuitBreaker.State.CLOSED);
    }
}
