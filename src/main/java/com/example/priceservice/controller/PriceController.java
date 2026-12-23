package com.example.priceservice.controller;

import com.example.priceservice.dto.AveragePriceResponse;
import com.example.priceservice.dto.PricePageResponse;
import com.example.priceservice.dto.PriceResponse;
import com.example.priceservice.dto.TrendResponse;
import com.example.priceservice.service.PriceService;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;

@RestController
@RequestMapping("/api/v1/prices")
public class PriceController {

    private final PriceService priceService;

    public PriceController(PriceService priceService) {
        this.priceService = priceService;
    }

    @GetMapping("/latest")
    public PriceResponse getLatest() {
        return priceService.getLatest();
    }

    @GetMapping("/average")
    public AveragePriceResponse getAverage(@RequestParam Instant from, @RequestParam Instant to) {
        return priceService.getAverage(from, to);
    }

    @GetMapping
    public PricePageResponse getPrices(
            @RequestParam Instant from,
            @RequestParam Instant to,
            @RequestParam(defaultValue = "0") @Min(value = 0, message = "page must be 0 or greater") int page,
            @RequestParam(defaultValue = "20")
            @Min(value = 1, message = "size must be from 1 to 100")
            @Max(value = 100, message = "size must be from 1 to 100") int size) {
        return priceService.getPrices(from, to, page, size);
    }

    @GetMapping("/trend")
    public TrendResponse getTrend(@RequestParam Instant from, @RequestParam Instant to) {
        return priceService.getTrend(from, to);
    }
}
