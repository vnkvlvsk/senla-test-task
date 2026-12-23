package com.example.priceservice.dto;

import com.example.priceservice.entity.Price;
import org.springframework.data.domain.Page;

import java.util.List;

public record PricePageResponse(
        List<PriceResponse> items,
        int page,
        int size,
        long totalElements,
        boolean hasNext
) {

    public static PricePageResponse from(Page<Price> page) {
        return new PricePageResponse(
                page.getContent().stream().map(PriceResponse::from).toList(),
                page.getNumber(),
                page.getSize(),
                page.getTotalElements(),
                page.hasNext());
    }
}
