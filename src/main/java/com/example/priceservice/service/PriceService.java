package com.example.priceservice.service;

import com.example.priceservice.dto.AveragePriceResponse;
import com.example.priceservice.dto.PricePageResponse;
import com.example.priceservice.dto.PriceResponse;
import com.example.priceservice.dto.TrendResponse;

import java.time.Instant;

public interface PriceService {

    PriceResponse getLatest();

    AveragePriceResponse getAverage(Instant from, Instant to);

    PricePageResponse getPrices(Instant from, Instant to, int page, int size);

    TrendResponse getTrend(Instant from, Instant to);
}
