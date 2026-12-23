package com.example.priceservice.exception;

import java.time.Duration;

public class BinanceRateLimitException extends RuntimeException {

    private final Duration retryAfter;

    public BinanceRateLimitException(String message, Duration retryAfter) {
        super(message);
        this.retryAfter = retryAfter;
    }

    public Duration getRetryAfter() {
        return retryAfter;
    }
}
