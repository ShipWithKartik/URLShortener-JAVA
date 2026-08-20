package com.urlshortener.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;

/**
 * Single database table that stores every shortened URL.
 * Each row maps a short code (e.g. "b") to its original long URL.
 */
@Entity
@Table(name = "url_mappings")
public class UrlMapping {

    // Auto-incremented primary key. We use this numeric ID as the input
    // to Base62 encoding to generate the short code.
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // The Base62-encoded version of the ID (e.g., ID 1 → "1", ID 62 → "10").
    // nullable = true because we need to save the entity FIRST to get the
    // auto-generated ID, then compute the Base62 code, then save again.
    @Column(unique = true)
    private String shortCode;

    // The original URL that the user wants to shorten
    @Column(nullable = false, length = 2048)
    private String longUrl;

    // Timestamp for tracking when the URL was shortened
    @Column(nullable = false)
    private LocalDateTime createdAt;

    // JPA requires a no-arg constructor
    public UrlMapping() {}

    public UrlMapping(String longUrl) {
        this.longUrl = longUrl;
        this.createdAt = LocalDateTime.now();
    }

    // --- Getters and Setters ---

    public Long getId() {
        return id;
    }

    public String getShortCode() {
        return shortCode;
    }

    public void setShortCode(String shortCode) {
        this.shortCode = shortCode;
    }

    public String getLongUrl() {
        return longUrl;
    }

    public void setLongUrl(String longUrl) {
        this.longUrl = longUrl;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }
}
