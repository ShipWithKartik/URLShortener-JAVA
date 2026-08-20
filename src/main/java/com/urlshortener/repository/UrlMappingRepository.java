package com.urlshortener.repository;

import com.urlshortener.entity.UrlMapping;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

/**
 * Spring Data JPA repository — Spring auto-generates the implementation at runtime.
 * We only need to declare the method signature; Spring derives the SQL query
 * from the method name ("findBy" + "ShortCode" → SELECT ... WHERE short_code = ?).
 */
public interface UrlMappingRepository extends JpaRepository<UrlMapping, Long> {

    Optional<UrlMapping> findByShortCode(String shortCode);
}
