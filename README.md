# URL Shortener

A Java 17 Spring Boot backend that shortens URLs, caches lookups in Redis, and rate-limits creation with a hand-written fixed-window algorithm.

Built for interview readability — every file is small, clearly named, and commented.

---

## Tech Stack

| Layer       | Technology                          |
|-------------|-------------------------------------|
| Framework   | Spring Boot 3.2 (Java 17)          |
| Database    | H2 (in-memory) via Spring Data JPA |
| Cache       | Redis (Lettuce) via Spring Data Redis |
| Build       | Maven                               |

---

## Project Structure

```
src/main/java/com/urlshortener/
├── UrlShortenerApplication.java        ← Entry point
├── entity/UrlMapping.java              ← JPA entity (the one database table)
├── repository/UrlMappingRepository.java ← Spring Data JPA interface
├── service/
│   ├── UrlShortenerService.java        ← Core logic: shorten + Base62 encoding
│   └── UrlCacheService.java            ← Cache-aside pattern (Redis + DB)
├── controller/UrlShortenerController.java ← Two REST endpoints
├── interceptor/RateLimitInterceptor.java  ← Fixed-window rate limiter
└── config/WebConfig.java               ← Registers the rate limiter
```

---

## How to Run Locally

### Prerequisites
- **Java 17** installed
- **Maven** installed (or use the Maven wrapper if present)
- **Redis** running locally on the default port (6379)

### Start Redis

```bash
# macOS (Homebrew)
brew services start redis

# Linux
sudo systemctl start redis

# Windows (if using WSL or Redis for Windows)
redis-server
```

### Start the Application

```bash
cd URLShortener
mvn spring-boot:run
```

The app starts at **http://localhost:8080**.  
H2 console is available at **http://localhost:8080/h2-console** (JDBC URL: `jdbc:h2:mem:urlshortener`, user: `sa`, no password).

---

## API Endpoints

### 1. Shorten a URL

```bash
curl -X POST http://localhost:8080/api/shorten \
  -H "Content-Type: application/json" \
  -d '{"url": "https://www.google.com/search?q=spring+boot"}'
```

**Response** (201 Created):
```json
{
  "shortUrl": "http://localhost:8080/1"
}
```

### 2. Redirect to Original URL

```bash
curl -v http://localhost:8080/1
```

**Response** (302 Found):
```
< HTTP/1.1 302
< Location: https://www.google.com/search?q=spring+boot
```

Or just open `http://localhost:8080/1` in a browser — it redirects automatically.

### 3. Rate Limiting (triggers after 10 requests in 60 seconds)

```bash
# Send 12 rapid requests — the last 2 should return 429
for i in $(seq 1 12); do
  echo "Request $i: $(curl -s -o /dev/null -w '%{http_code}' -X POST \
    http://localhost:8080/api/shorten \
    -H 'Content-Type: application/json' \
    -d '{"url": "https://example.com"}')"
done
```

**Expected output:**
```
Request 1: 201
...
Request 10: 201
Request 11: 429
Request 12: 429
```

---

## How Caching Works (Interview Answer)

> When a user hits `GET /{shortCode}`, the app first checks Redis for the short-code-to-URL mapping. If Redis has it (cache hit), the URL is returned instantly without touching the database. If Redis doesn't have it (cache miss), the app queries the H2 database, stores the result in Redis with a 24-hour TTL for future requests, and then returns the URL. This is called the **cache-aside** pattern — the application is responsible for reading from and writing to the cache, rather than the cache being automatically synchronized with the database. We also proactively cache new URLs right when they're created, so even the very first redirect for a new short code is a cache hit.

## How Rate Limiting Works (Interview Answer)

> The rate limiter uses a **fixed-window** algorithm implemented as a Spring `HandlerInterceptor`. It maintains a `ConcurrentHashMap` where each key is a client IP address and each value tracks the request count and the window start timestamp. When a request arrives, if the current time is still within the 60-second window, the counter increments; if the window has expired, the counter resets to 1. If the count exceeds 10, the interceptor short-circuits the request and returns HTTP 429 (Too Many Requests) before it ever reaches the controller. The interceptor is registered only on `POST /api/shorten` — redirect lookups are not rate-limited. A known limitation of fixed-window is that bursts at the boundary of two windows could temporarily allow up to 2× the limit, which is an acceptable trade-off for simplicity.
