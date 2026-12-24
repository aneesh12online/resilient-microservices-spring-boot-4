package dev.resilientshop.order.web;

import dev.resilientshop.order.deadline.DeadlineExceededException;
import io.github.resilience4j.bulkhead.BulkheadFullException;
import io.github.resilience4j.circuitbreaker.CallNotPermittedException;
import io.github.resilience4j.ratelimiter.RequestNotPermitted;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.resilience.InvocationRejectedException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.client.ResourceAccessException;

/** Turns protection exceptions into honest HTTP answers. */
@RestControllerAdvice
public class ResilienceErrors {

    @ExceptionHandler(RequestNotPermitted.class)
    ResponseEntity<ProblemDetail> tooMany(RequestNotPermitted e) {
        return answer(HttpStatus.TOO_MANY_REQUESTS, "1", "Too many requests");
    }

    @ExceptionHandler({CallNotPermittedException.class, BulkheadFullException.class,
            InvocationRejectedException.class})
    ResponseEntity<ProblemDetail> overloaded(RuntimeException e) {
        return answer(HttpStatus.SERVICE_UNAVAILABLE, "5", "Temporarily unavailable");
    }

    @ExceptionHandler({ResourceAccessException.class, DeadlineExceededException.class})
    ResponseEntity<ProblemDetail> timedOut(RuntimeException e) {
        return answer(HttpStatus.GATEWAY_TIMEOUT, "5", "A dependency did not answer in time");
    }

    private static ResponseEntity<ProblemDetail> answer(HttpStatus status,
            String retryAfter, String title) {
        ProblemDetail body = ProblemDetail.forStatus(status);
        body.setTitle(title);
        return ResponseEntity.status(status).header("Retry-After", retryAfter).body(body);
    }
}
