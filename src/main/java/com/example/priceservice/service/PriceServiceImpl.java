package com.example.priceservice.service;

import com.example.priceservice.config.BinanceProperties;
import com.example.priceservice.dto.AveragePriceResponse;
import com.example.priceservice.dto.PricePageResponse;
import com.example.priceservice.dto.PriceResponse;
import com.example.priceservice.dto.Trend;
import com.example.priceservice.dto.TrendResponse;
import com.example.priceservice.exception.InvalidPeriodException;
import com.example.priceservice.exception.PriceNotFoundException;
import com.example.priceservice.repository.PriceRepository;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.List;

@Service
public class PriceServiceImpl implements PriceService {

    private static final int PRICE_SCALE = 8;
    private static final int MIN_PRICES_FOR_TREND = 2;
    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);
    private static final BigDecimal FLAT_THRESHOLD_PERCENT = new BigDecimal("0.1");

    private final PriceRepository priceRepository;
    private final String symbol;

    public PriceServiceImpl(PriceRepository priceRepository, BinanceProperties properties) {
        this.priceRepository = priceRepository;
        this.symbol = properties.symbol();
    }

    @Override
    public PriceResponse getLatest() {
        return priceRepository.findFirstBySymbolOrderByFetchedAtDesc(symbol)
                .map(PriceResponse::from)
                .orElseThrow(() -> new PriceNotFoundException("No saved prices for " + symbol));
    }

    @Override
    public AveragePriceResponse getAverage(Instant from, Instant to) {
        validatePeriod(from, to);
        BigDecimal average = priceRepository.findAveragePrice(symbol, from, to)
                .orElseThrow(() -> new PriceNotFoundException("No saved prices for the given period"));
        return new AveragePriceResponse(average.setScale(PRICE_SCALE, RoundingMode.HALF_UP));
    }

    @Override
    public PricePageResponse getPrices(Instant from, Instant to, int page, int size) {
        validatePeriod(from, to);
        PageRequest pageRequest = PageRequest.of(page, size, Sort.by("fetchedAt").descending());
        return PricePageResponse.from(
                priceRepository.findBySymbolAndFetchedAtBetween(symbol, from, to, pageRequest));
    }

    @Override
    public TrendResponse getTrend(Instant from, Instant to) {
        validatePeriod(from, to);
        List<BigDecimal> prices = priceRepository.findPriceValues(symbol, from, to);
        if (prices.size() < MIN_PRICES_FOR_TREND) {
            throw new PriceNotFoundException("Not enough saved prices to calculate the trend for the given period");
        }
        return new TrendResponse(symbol, from, to, calculateTrend(prices));
    }

    private Trend calculateTrend(List<BigDecimal> prices) {
        int middle = prices.size() / 2;
        BigDecimal firstAverage = average(prices.subList(0, middle));
        BigDecimal secondAverage = average(prices.subList(middle, prices.size()));

        BigDecimal changePercent = secondAverage.subtract(firstAverage)
                .multiply(HUNDRED)
                .divide(firstAverage, PRICE_SCALE, RoundingMode.HALF_UP);

        if (changePercent.abs().compareTo(FLAT_THRESHOLD_PERCENT) <= 0) {
            return Trend.FLAT;
        }
        return changePercent.signum() > 0 ? Trend.UPWARD : Trend.DOWNWARD;
    }

    private BigDecimal average(List<BigDecimal> prices) {
        BigDecimal sum = prices.stream().reduce(BigDecimal.ZERO, BigDecimal::add);
        return sum.divide(BigDecimal.valueOf(prices.size()), PRICE_SCALE, RoundingMode.HALF_UP);
    }

    private void validatePeriod(Instant from, Instant to) {
        if (from.isAfter(to)) {
            throw new InvalidPeriodException("'from' must not be after 'to'");
        }
    }
}
