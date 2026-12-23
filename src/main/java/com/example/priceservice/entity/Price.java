package com.example.priceservice.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "prices")
public class Price {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(nullable = false)
    private String symbol;

    @Column(nullable = false, precision = 20, scale = 8)
    private BigDecimal price;

    @Column(nullable = false)
    private Instant closeTime;

    @Column(nullable = false)
    private Instant fetchedAt;

    protected Price() {
    }

    public Price(String symbol, BigDecimal price, Instant closeTime, Instant fetchedAt) {
        this.symbol = symbol;
        this.price = price;
        this.closeTime = closeTime;
        this.fetchedAt = fetchedAt;
    }

    public UUID getId() {
        return id;
    }

    public String getSymbol() {
        return symbol;
    }

    public BigDecimal getPrice() {
        return price;
    }

    public Instant getCloseTime() {
        return closeTime;
    }

    public Instant getFetchedAt() {
        return fetchedAt;
    }
}
