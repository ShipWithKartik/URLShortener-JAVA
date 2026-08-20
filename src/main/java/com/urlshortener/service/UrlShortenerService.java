package com.urlshortener.service;

import com.urlshortener.entity.UrlMapping;
import com.urlshortener.repository.UrlMappingRepository;
import org.springframework.stereotype.Service;

/**
 * Core business logic for URL shortening.
 * Orchestrates: save to DB → generate Base62 code → cache in Redis.
 */
@Service
public class UrlShortenerService {

    private final UrlMappingRepository urlMappingRepository;
    private final UrlCacheService urlCacheService;

    // Base62 alphabet: digits + uppercase + lowercase = 62 characters.
    // This gives us short, URL-safe codes with no special characters.
    private static final String BASE62_ALPHABET =
            "0123456789ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz";

    public UrlShortenerService(UrlMappingRepository urlMappingRepository,
                               UrlCacheService urlCacheService) {
        this.urlMappingRepository = urlMappingRepository;
        this.urlCacheService = urlCacheService;
    }

    /**
     * Shorten a long URL:
     *   1. Save a new UrlMapping to get an auto-generated ID from the database.
     *   2. Convert that numeric ID to a Base62 string (e.g., ID=1 → "1", ID=63 → "11").
     *   3. Update the entity with the short code and save again.
     *   4. Proactively cache the mapping in Redis.
     *
     * We save twice because we need the auto-generated ID first to compute the code.
     * This is a simple trade-off: two DB writes at creation time to avoid needing
     * a separate ID-generation strategy.
     */
    public UrlMapping shortenUrl(String longUrl) {
        // First save: JPA assigns an auto-incremented ID
        UrlMapping mapping = new UrlMapping(longUrl);
        mapping = urlMappingRepository.save(mapping);

        // Convert the numeric ID to a short alphanumeric string
        String shortCode = toBase62(mapping.getId());
        mapping.setShortCode(shortCode);

        // Second save: persist the generated short code
        mapping = urlMappingRepository.save(mapping);

        // Proactively cache so the first redirect is already a cache hit
        urlCacheService.cacheUrl(shortCode, longUrl);

        return mapping;
    }

    /**
     * Look up the original URL for a short code.
     * Delegates entirely to UrlCacheService which handles cache-aside.
     */
    public String getLongUrl(String shortCode) {
        return urlCacheService.getLongUrl(shortCode);
    }

    /**
     * Convert a positive number to a Base62 string.
     *
     * Works the same way as converting decimal to binary, but with base 62:
     *   - Repeatedly divide by 62 and use the remainder to pick a character.
     *   - Example: ID=125 → 125 % 62 = 1 → '1', 125 / 62 = 2 → 2 % 62 = 2 → '2'
     *     → reversed: "21"
     *
     * Why Base62? It produces short, URL-safe strings using only [0-9, A-Z, a-z].
     * No special characters that would need URL-encoding.
     */
    private String toBase62(long id) {
        StringBuilder sb = new StringBuilder();

        while (id > 0) {
            int remainder = (int) (id % 62);
            sb.append(BASE62_ALPHABET.charAt(remainder));
            id /= 62;
        }

        // The remainders come out in reverse order (least-significant digit first),
        // so we reverse to get the correct Base62 representation.
        return sb.reverse().toString();
    }
}
