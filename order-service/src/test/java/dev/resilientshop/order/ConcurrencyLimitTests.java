package dev.resilientshop.order;

import static com.github.tomakehurst.wiremock.client.WireMock.*;
import static org.assertj.core.api.Assertions.assertThat;

import dev.resilientshop.order.report.ReportClient;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.function.Supplier;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.resilience.InvocationRejectedException;

class ConcurrencyLimitTests extends Stubs {

    @Autowired
    ReportClient reports;

    private List<Future<String>> callSixAtOnce(Supplier<String> call) {
        SERVER.stubFor(get("/api/report").willReturn(ok("r").withFixedDelay(300)));
        List<Future<String>> results = new ArrayList<>();
        try (var executor = Executors.newVirtualThreadPerTaskExecutor()) {
            for (int i = 0; i < 6; i++) {
                results.add(executor.submit(call::get));
            }
        }
        return results;
    }

    @Test
    void rejectPolicyFailsTheExtraCallersAtOnce() {
        var results = callSixAtOnce(reports::monthlyOrFail);

        long rejected = results.stream()
                .filter(f -> f.state() == Future.State.FAILED)
                .filter(f -> f.exceptionNow() instanceof InvocationRejectedException)
                .count();
        assertThat(rejected).isEqualTo(4);
        SERVER.verify(2, getRequestedFor(urlEqualTo("/api/report")));
    }

    @Test
    void blockPolicyWaitsForATurnButNotForever() {
        var results = callSixAtOnce(reports::monthly);

        long ok = results.stream().filter(f -> f.state() == Future.State.SUCCESS).count();
        // two run at once, two more get a turn within 500 ms, the rest give up
        assertThat(ok).isBetween(3L, 5L);
    }
}
