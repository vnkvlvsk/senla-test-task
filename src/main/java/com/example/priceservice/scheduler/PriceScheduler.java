package com.example.priceservice.scheduler;

import com.example.priceservice.exception.BinanceRateLimitException;
import com.example.priceservice.service.PriceFetchService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Instant;

@Component
public class PriceScheduler {

    private static final Logger log = LoggerFactory.getLogger(PriceScheduler.class);

    private final PriceFetchService priceFetchService;
    private Instant pausedUntil = Instant.EPOCH;

    public PriceScheduler(PriceFetchService priceFetchService) {
        this.priceFetchService = priceFetchService;
    }

    @Scheduled(fixedDelayString = "${app.binance.poll-interval}")
    public void pollPrice() {
        if (Instant.now().isBefore(pausedUntil)) {
            log.info("Polling is paused until {} because of Binance rate limit", pausedUntil);
            return;
        }
        try {
            priceFetchService.fetchAndSave();
        } catch (BinanceRateLimitException e) {
            pausedUntil = Instant.now().plus(e.getRetryAfter());
            log.warn("{}, polling is paused until {}", e.getMessage(), pausedUntil);
        } catch (Exception e) {
            log.error("Failed to update price, next attempt will be made on schedule", e);
        }
    }
}
