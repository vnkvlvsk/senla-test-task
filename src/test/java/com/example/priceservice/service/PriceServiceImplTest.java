package com.example.priceservice.service;

import com.example.priceservice.config.BinanceProperties;
import com.example.priceservice.dto.Trend;
import com.example.priceservice.exception.InvalidPeriodException;
import com.example.priceservice.exception.PriceNotFoundException;
import com.example.priceservice.repository.PriceRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PriceServiceImplTest {

    private static final String SYMBOL = "BNBUSDT";
    private static final Instant FROM = Instant.parse("2026-09-01T00:00:00Z");
    private static final Instant TO = Instant.parse("2026-09-30T00:00:00Z");

    @Mock
    private PriceRepository priceRepository;

    private PriceServiceImpl priceService;

    @BeforeEach
    void setUp() {
        BinanceProperties properties = new BinanceProperties("http://localhost", SYMBOL,
                Duration.ofSeconds(1), Duration.ofSeconds(1));
        priceService = new PriceServiceImpl(priceRepository, properties);
    }

    @ParameterizedTest
    @CsvSource({
            "100 101 102 103, UPWARD",
            "103 102 101 100, DOWNWARD",
            "100 100 100 100, FLAT",
            "100 100.1, FLAT",
            "100 99.9, FLAT",
            "100 100.11, UPWARD",
            "100 100 120 99, UPWARD",
            "100 110 120, UPWARD"
    })
    void calculatesTrend(String prices, Trend expected) {
        when(priceRepository.findPriceValues(SYMBOL, FROM, TO)).thenReturn(toPrices(prices));

        assertThat(priceService.getTrend(FROM, TO).trend()).isEqualTo(expected);
    }

    @Test
    void trendRequiresAtLeastTwoPrices() {
        when(priceRepository.findPriceValues(SYMBOL, FROM, TO)).thenReturn(toPrices("100"));

        assertThatThrownBy(() -> priceService.getTrend(FROM, TO)).isInstanceOf(PriceNotFoundException.class);
    }

    @Test
    void roundsAverageToPriceScale() {
        when(priceRepository.findAveragePrice(SYMBOL, FROM, TO))
                .thenReturn(Optional.of(new BigDecimal("10.123456785")));

        assertThat(priceService.getAverage(FROM, TO).averagePrice()).isEqualTo(new BigDecimal("10.12345679"));
    }

    @Test
    void averageWithoutDataIsNotFound() {
        when(priceRepository.findAveragePrice(SYMBOL, FROM, TO)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> priceService.getAverage(FROM, TO)).isInstanceOf(PriceNotFoundException.class);
    }

    @Test
    void rejectsPeriodWhenFromIsAfterTo() {
        assertThatThrownBy(() -> priceService.getAverage(TO, FROM)).isInstanceOf(InvalidPeriodException.class);
        verifyNoInteractions(priceRepository);
    }

    private List<BigDecimal> toPrices(String prices) {
        return Arrays.stream(prices.split(" ")).map(BigDecimal::new).toList();
    }
}
