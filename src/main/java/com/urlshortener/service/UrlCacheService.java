package com.urlshortener.service;

import com.urlshortener.entity.UrlMapping;
import com.urlshortener.repository.UrlMappingRepository;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.Optional;

/**
 * Implements the CACHE-ASIDE pattern for URL lookups:
 *
 *   1. Check Redis for the shortCode → longUrl mapping.
 *   2. If found (cache HIT), return it immediately — no database query needed.
 *   3. If not found (cache MISS), query the database.
 *   4. If the database has it, store it in Redis for next time, then return it.
 *
 * This is a separate class so you can point to it in an interview and say:
 * "This is my caching layer — it sits between the service and the database."
 */
@Service
public class UrlCacheService {

    // StringRedisTemplate is a Spring-provided helper that stores both keys
    // and values as plain Strings in Redis. We don't need complex serialization
    // because we're just storing shortCode → longUrl (both are strings).
    private final StringRedisTemplate redisTemplate;
    private final UrlMappingRepository urlMappingRepository;

    // Cached entries expire after 24 hours so Redis doesn't grow forever
    private static final Duration CACHE_TTL = Duration.ofHours(24);

    // Redis key prefix to namespace our keys (e.g., "url:abc123")
    private static final String CACHE_PREFIX = "url:";

    public UrlCacheService(StringRedisTemplate redisTemplate,
                           UrlMappingRepository urlMappingRepository) {
        this.redisTemplate = redisTemplate;
        this.urlMappingRepository = urlMappingRepository;
    }

    /**
     * Look up the long URL for a given short code using cache-aside.
     *
     * @return the long URL, or null if the short code doesn't exist anywhere
     */
    public String getLongUrl(String shortCode) {
        String cacheKey = CACHE_PREFIX + shortCode;

        // Step 1: Check Redis cache first (fast — in-memory lookup)
        String cachedUrl = redisTemplate.opsForValue().get(cacheKey);

        if (cachedUrl != null) {
            // Cache HIT — return immediately, no database query needed
            return cachedUrl;
        }

        // Step 2: Cache MISS — fall through to the database (slower — disk I/O)
        Optional<UrlMapping> mapping = urlMappingRepository.findByShortCode(shortCode);

        if (mapping.isPresent()) {
            String longUrl = mapping.get().getLongUrl();

            // Step 3: Populate the cache so the NEXT request for this code is fast
            redisTemplate.opsForValue().set(cacheKey, longUrl, CACHE_TTL);

            return longUrl;
        }

        // Short code doesn't exist in the database either
        return null;
    }

    /**
     * Proactively cache a mapping right after creation,
     * so the very first redirect is already a cache hit.
     */
    public void cacheUrl(String shortCode, String longUrl) {
        redisTemplate.opsForValue().set(CACHE_PREFIX + shortCode, longUrl, CACHE_TTL);
    }
}
