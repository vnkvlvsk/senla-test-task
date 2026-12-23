package com.example.priceservice.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

@ConfigurationProperties("app.binance")
public record BinanceProperties(
        String baseUrl,
        String symbol,
        Duration connectTimeout,
        Duration readTimeout
) {
}
