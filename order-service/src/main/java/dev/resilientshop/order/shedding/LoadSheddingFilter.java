package dev.resilientshop.order.shedding;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.concurrent.atomic.AtomicInteger;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Refuses work early when too much is already in flight. Low-priority
 * requests are refused first, so checkout keeps working.
 */
@Component
public class LoadSheddingFilter extends OncePerRequestFilter {

    private final AtomicInteger inFlight = new AtomicInteger();
    private final int limit;

    public LoadSheddingFilter(@Value("${shop.shedding.max-in-flight:200}") int limit) {
        this.limit = limit;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request,
            HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        boolean low = "low".equals(request.getHeader("X-Priority"));
        // low priority may only use half of the capacity
        int allowed = low ? limit / 2 : limit;
        if (inFlight.incrementAndGet() > allowed) {
            inFlight.decrementAndGet();
            response.setStatus(503);
            response.setHeader("Retry-After", "2");
            return;
        }
        try {
            chain.doFilter(request, response);
        } finally {
            inFlight.decrementAndGet();
        }
    }

    /** For tests and metrics. */
    public int inFlight() {
        return inFlight.get();
    }
}
