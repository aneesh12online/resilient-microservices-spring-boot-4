package dev.resilientshop.order.deadline;

import java.io.IOException;
import java.time.Duration;
import java.util.Optional;
import org.springframework.http.HttpRequest;
import org.springframework.http.client.ClientHttpRequestExecution;
import org.springframework.http.client.ClientHttpRequestInterceptor;
import org.springframework.http.client.ClientHttpResponse;

/** Refuses to start a call that cannot finish, and passes the budget on. */
public class DeadlineInterceptor implements ClientHttpRequestInterceptor {

    private static final Duration MINIMUM_USEFUL = Duration.ofMillis(20);

    @Override
    public ClientHttpResponse intercept(HttpRequest request, byte[] body,
            ClientHttpRequestExecution execution) throws IOException {
        Optional<Duration> remaining = Deadline.remaining();
        if (remaining.isPresent()) {
            Duration left = remaining.get();
            if (left.compareTo(MINIMUM_USEFUL) < 0) {
                throw new DeadlineExceededException(
                        "No time left to call " + request.getURI());
            }
            request.getHeaders().set(Deadline.HEADER, Long.toString(left.toMillis()));
        }
        return execution.execute(request, body);
    }
}
