package com.example.priceservice.client;

import java.math.BigDecimal;

public record AvgPriceResponse(BigDecimal price, Long closeTime) {
}
