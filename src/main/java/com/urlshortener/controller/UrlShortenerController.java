package com.urlshortener.controller;

import com.urlshortener.entity.UrlMapping;
import com.urlshortener.service.UrlShortenerService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import jakarta.servlet.http.HttpServletRequest;
import java.net.URI;
import java.util.Map;

/**
 * REST controller with exactly two endpoints:
 *   POST /api/shorten  → create a shortened URL
 *   GET  /{shortCode}  → redirect to the original URL
 */
@RestController
public class UrlShortenerController {

    private final UrlShortenerService urlShortenerService;

    public UrlShortenerController(UrlShortenerService urlShortenerService) {
        this.urlShortenerService = urlShortenerService;
    }

    /**
     * POST /api/shorten
     * Request body:  { "url": "https://example.com/some/long/path" }
     * Response body:  { "shortUrl": "http://localhost:8080/b" }
     *
     * We use Map<String, String> instead of a DTO class to keep the project flat —
     * one less file to explain in an interview.
     */
    @PostMapping("/api/shorten")
    public ResponseEntity<Map<String, String>> shortenUrl(
            @RequestBody Map<String, String> request,
            HttpServletRequest httpRequest) {

        String longUrl = request.get("url");

        // Basic validation — just check that a URL was provided
        if (longUrl == null || longUrl.isBlank()) {
            return ResponseEntity.badRequest().body(
                Map.of("error", "Missing 'url' field in request body")
            );
        }

        UrlMapping mapping = urlShortenerService.shortenUrl(longUrl);

        // Build the full short URL using the current server's address
        // e.g., "http://localhost:8080" + "/" + "b" → "http://localhost:8080/b"
        String baseUrl = httpRequest.getScheme() + "://" + httpRequest.getServerName()
                         + ":" + httpRequest.getServerPort();
        String shortUrl = baseUrl + "/" + mapping.getShortCode();

        return ResponseEntity.status(HttpStatus.CREATED).body(
            Map.of("shortUrl", shortUrl)
        );
    }

    /**
     * GET /{shortCode}
     * Looks up the original URL and sends a 302 redirect.
     * 302 (temporary redirect) is used instead of 301 (permanent) so browsers
     * don't cache the redirect — this lets us track visits if needed later.
     */
    @GetMapping("/{shortCode}")
    public ResponseEntity<Void> redirect(@PathVariable String shortCode) {
        String longUrl = urlShortenerService.getLongUrl(shortCode);

        if (longUrl == null) {
            return ResponseEntity.notFound().build();
        }

        // 302 redirect: tells the browser "go to this URL instead"
        return ResponseEntity.status(HttpStatus.FOUND)
                .location(URI.create(longUrl))
                .build();
    }
}
