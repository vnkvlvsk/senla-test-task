package com.example.priceservice.scheduler;

import com.example.priceservice.exception.BinanceRateLimitException;
import com.example.priceservice.service.PriceFetchService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Duration;

import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class PriceSchedulerTest {

    @Mock
    private PriceFetchService priceFetchService;

    @InjectMocks
    private PriceScheduler priceScheduler;

    @Test
    void continuesPollingAfterError() {
        doThrow(new RuntimeException("Binance is unavailable")).when(priceFetchService).fetchAndSave();

        priceScheduler.pollPrice();
        priceScheduler.pollPrice();

        verify(priceFetchService, times(2)).fetchAndSave();
    }

    @Test
    void skipsPollingWhileRateLimitIsActive() {
        doThrow(new BinanceRateLimitException("Rate limit", Duration.ofMinutes(1)))
                .when(priceFetchService).fetchAndSave();

        priceScheduler.pollPrice();
        priceScheduler.pollPrice();

        verify(priceFetchService, times(1)).fetchAndSave();
    }

    @Test
    void resumesPollingAfterRateLimitPause() {
        doThrow(new BinanceRateLimitException("Rate limit", Duration.ZERO))
                .when(priceFetchService).fetchAndSave();

        priceScheduler.pollPrice();
        priceScheduler.pollPrice();

        verify(priceFetchService, times(2)).fetchAndSave();
    }
}
