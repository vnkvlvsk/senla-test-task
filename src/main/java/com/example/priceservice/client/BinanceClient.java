package com.example.priceservice.client;

import com.example.priceservice.exception.BinanceRateLimitException;
import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;

import java.time.Duration;

@Component
public class BinanceClient {

    private static final int TOO_MANY_REQUESTS = 429;
    private static final int IP_BANNED = 418;

    private final RestClient restClient;

    public BinanceClient(RestClient binanceRestClient) {
        this.restClient = binanceRestClient;
    }

    public AvgPriceResponse getAvgPrice(String symbol) {
        try {
            return restClient.get()
                    .uri("/api/v3/avgPrice?symbol={symbol}", symbol)
                    .retrieve()
                    .body(AvgPriceResponse.class);
        } catch (HttpClientErrorException e) {
            int status = e.getStatusCode().value();
            String retryAfter = e.getResponseHeaders().getFirst(HttpHeaders.RETRY_AFTER);
            if ((status == TOO_MANY_REQUESTS || status == IP_BANNED) && retryAfter != null) {
                throw new BinanceRateLimitException("Binance rate limit exceeded, status " + status,
                        Duration.ofSeconds(Long.parseLong(retryAfter)));
            }
            throw e;
        }
    }
}
