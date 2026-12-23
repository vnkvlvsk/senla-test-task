package com.example.priceservice.service;

import com.example.priceservice.client.AvgPriceResponse;
import com.example.priceservice.client.BinanceClient;
import com.example.priceservice.config.BinanceProperties;
import com.example.priceservice.entity.Price;
import com.example.priceservice.repository.PriceRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.time.temporal.ChronoUnit;

@Service
public class PriceFetchServiceImpl implements PriceFetchService {

    private static final Logger log = LoggerFactory.getLogger(PriceFetchServiceImpl.class);

    private final BinanceClient binanceClient;
    private final PriceRepository priceRepository;
    private final String symbol;

    public PriceFetchServiceImpl(BinanceClient binanceClient, PriceRepository priceRepository,
                                 BinanceProperties properties) {
        this.binanceClient = binanceClient;
        this.priceRepository = priceRepository;
        this.symbol = properties.symbol();
    }

    @Override
    public void fetchAndSave() {
        AvgPriceResponse response = binanceClient.getAvgPrice(symbol);

        Instant fetchedAt = Instant.now().truncatedTo(ChronoUnit.SECONDS);
        Instant closeTime = Instant.ofEpochMilli(response.closeTime());

        if (priceRepository.existsBySymbolAndCloseTime(symbol, closeTime)) {
            log.info("Price for {} with closeTime {} is already saved, skipping", symbol, closeTime);
            return;
        }

        priceRepository.save(new Price(symbol, response.price(), closeTime, fetchedAt));
        log.info("Saved price {} for {}, fetchedAt {}", response.price(), symbol, fetchedAt);
    }
}
