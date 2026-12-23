package com.example.priceservice.repository;

import com.example.priceservice.entity.Price;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface PriceRepository extends JpaRepository<Price, UUID> {

    boolean existsBySymbolAndCloseTime(String symbol, Instant closeTime);

    Optional<Price> findFirstBySymbolOrderByFetchedAtDesc(String symbol);

    Page<Price> findBySymbolAndFetchedAtBetween(String symbol, Instant from, Instant to, Pageable pageable);

    @Query(value = """
            SELECT AVG(price)
            FROM prices
            WHERE symbol = :symbol AND fetched_at BETWEEN :from AND :to
            """, nativeQuery = true)
    Optional<BigDecimal> findAveragePrice(String symbol, Instant from, Instant to);

    @Query("""
            SELECT p.price
            FROM Price p
            WHERE p.symbol = :symbol AND p.fetchedAt BETWEEN :from AND :to
            ORDER BY p.fetchedAt
            """)
    List<BigDecimal> findPriceValues(String symbol, Instant from, Instant to);
}
