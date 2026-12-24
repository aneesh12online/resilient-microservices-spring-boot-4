package dev.resilientshop.order.report;

import org.springframework.resilience.annotation.ConcurrencyLimit;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

@Component
public class ReportClient {

    private final RestClient client;

    public ReportClient(RestClient reportRestClient) {
        this.client = reportRestClient;
    }

    /** At most two reports at once; others wait up to 500 ms for a turn. */
    @ConcurrencyLimit(limit = 2, accessTimeout = "500ms")
    public String monthly() {
        return client.get().uri("/api/report").retrieve().body(String.class);
    }

    /** At most two at once; others are refused at once. */
    @ConcurrencyLimit(limit = 2, policy = ConcurrencyLimit.ThrottlePolicy.REJECT)
    public String monthlyOrFail() {
        return client.get().uri("/api/report").retrieve().body(String.class);
    }
}
