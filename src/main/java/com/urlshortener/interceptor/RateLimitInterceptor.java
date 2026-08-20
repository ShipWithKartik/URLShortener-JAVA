package com.urlshortener.interceptor;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

import java.util.concurrent.ConcurrentHashMap;

/**
 * Fixed-window rate limiter implemented as a Spring HandlerInterceptor.
 *
 * HOW IT WORKS:
 *   - Each client IP gets a "window" that lasts WINDOW_SIZE_MS milliseconds (60s).
 *   - Within that window, the client can make at most MAX_REQUESTS requests (10).
 *   - When the window expires, the counter resets automatically on the next request.
 *
 * WHY FIXED WINDOW (and not sliding window or token bucket)?
 *   - It's the simplest rate-limiting algorithm: just a counter and a timestamp.
 *   - Easy to whiteboard: "I track how many requests each IP made in the current
 *     60-second window. If they exceed 10, I return HTTP 429."
 *
 * KNOWN LIMITATION:
 *   A burst at the boundary of two windows could allow up to 2× the limit
 *   (e.g., 10 requests at second 59, then 10 more at second 61). This is a
 *   well-known trade-off of fixed-window — acceptable for this project's scope.
 */
@Component
public class RateLimitInterceptor implements HandlerInterceptor {

    // Maximum number of requests allowed per window
    private static final int MAX_REQUESTS = 10;

    // Window duration in milliseconds (60 seconds)
    private static final long WINDOW_SIZE_MS = 60_000;

    // Maps each client IP → [requestCount, windowStartTimestamp].
    // ConcurrentHashMap is thread-safe for concurrent web requests.
    // We use long[] instead of a separate class to keep things dead simple.
    private final ConcurrentHashMap<String, long[]> requestCounts = new ConcurrentHashMap<>();

    /**
     * Called BEFORE the controller method. Return true = allow, false = block.
     */
    @Override
    public boolean preHandle(HttpServletRequest request,
                             HttpServletResponse response,
                             Object handler) throws Exception {

        String clientIp = request.getRemoteAddr();
        long now = System.currentTimeMillis();

        // compute() is atomic — it locks the entry for this IP while we update it,
        // so two simultaneous requests from the same IP won't cause a race condition.
        long[] window = requestCounts.compute(clientIp, (ip, existing) -> {

            if (existing == null || (now - existing[1]) >= WINDOW_SIZE_MS) {
                // Either first request from this IP, or the window has expired.
                // Start a fresh window with count = 1.
                return new long[]{1, now};
            }

            // Still within the current window — increment the request counter
            existing[0]++;
            return existing;
        });

        // After the atomic update, check if this request pushed us over the limit
        if (window[0] > MAX_REQUESTS) {
            response.setStatus(429);
            response.setContentType("application/json");
            response.getWriter().write(
                "{\"error\": \"Rate limit exceeded. Max " + MAX_REQUESTS
                + " requests per " + (WINDOW_SIZE_MS / 1000) + " seconds.\"}"
            );
            // Returning false tells Spring: stop here, don't call the controller method
            return false;
        }

        // Under the limit — let the request through to the controller
        return true;
    }
}
