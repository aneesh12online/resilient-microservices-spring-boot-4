package dev.resilientshop.order.deadline;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.time.Duration;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

/** Reads the caller's budget, or gives the request a default one. */
@Component
public class DeadlineFilter extends OncePerRequestFilter {

    private static final Duration DEFAULT_BUDGET = Duration.ofSeconds(3);

    @Override
    protected void doFilterInternal(HttpServletRequest request,
            HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String header = request.getHeader(Deadline.HEADER);
        Duration budget = DEFAULT_BUDGET;
        if (header != null) {
            long asked = Long.parseLong(header);
            // never trust a caller to ask for more than we allow
            budget = Duration.ofMillis(Math.min(asked, DEFAULT_BUDGET.toMillis()));
        }
        Deadline.startWith(budget);
        try {
            chain.doFilter(request, response);
        } finally {
            Deadline.clear();
        }
    }
}
