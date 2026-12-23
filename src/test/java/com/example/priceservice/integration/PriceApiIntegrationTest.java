package com.example.priceservice.integration;

import com.example.priceservice.entity.Price;
import com.example.priceservice.repository.PriceRepository;
import com.example.priceservice.scheduler.PriceScheduler;
import com.github.tomakehurst.wiremock.client.ResponseDefinitionBuilder;
import com.github.tomakehurst.wiremock.junit5.WireMockExtension;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.math.BigDecimal;
import java.time.Instant;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.okJson;
import static com.github.tomakehurst.wiremock.client.WireMock.urlPathEqualTo;
import static com.github.tomakehurst.wiremock.core.WireMockConfiguration.wireMockConfig;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.matchesPattern;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = "app.scheduling.enabled=false")
@AutoConfigureMockMvc
@Testcontainers
class PriceApiIntegrationTest {

    private static final String SYMBOL = "BNBUSDT";
    private static final String PERIOD = "from=2026-09-01T00:00:00Z&to=2026-09-01T00:02:00Z";

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine");

    @RegisterExtension
    static WireMockExtension binance = WireMockExtension.newInstance()
            .options(wireMockConfig().dynamicPort())
            .build();

    @DynamicPropertySource
    static void binanceProperties(DynamicPropertyRegistry registry) {
        registry.add("app.binance.base-url", binance::baseUrl);
    }

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private PriceScheduler priceScheduler;
    @Autowired
    private PriceRepository priceRepository;

    @BeforeEach
    void cleanDatabase() {
        priceRepository.deleteAll();
    }

    @Test
    void savesPriceFromBinanceAndReturnsItAsLatest() throws Exception {
        stubBinance(okJson("{\"mins\":5,\"price\":\"451.69066491\",\"closeTime\":1798012975726}"));

        priceScheduler.pollPrice();

        mockMvc.perform(get("/api/v1/prices/latest"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.symbol").value(SYMBOL))
                .andExpect(jsonPath("$.price").value("451.69066491"))
                .andExpect(jsonPath("$.fetchedAt",
                        matchesPattern("\\d{4}-\\d{2}-\\d{2}T\\d{2}:\\d{2}:\\d{2}Z")));
    }

    @Test
    void doesNotDuplicatePriceWithSameCloseTime() {
        stubBinance(okJson("{\"mins\":5,\"price\":\"451.69066491\",\"closeTime\":1798012975726}"));

        priceScheduler.pollPrice();
        priceScheduler.pollPrice();

        assertThat(priceRepository.count()).isEqualTo(1);
    }

    @Test
    void continuesToSavePricesAfterBinanceFailure() {
        stubBinance(aResponse().withStatus(500));
        priceScheduler.pollPrice();
        assertThat(priceRepository.count()).isZero();

        stubBinance(okJson("{\"mins\":5,\"price\":\"452.00000000\",\"closeTime\":1798013005726}"));
        priceScheduler.pollPrice();
        assertThat(priceRepository.count()).isEqualTo(1);
    }

    @Test
    void calculatesAverageForPeriodIncludingBounds() throws Exception {
        savePrices();

        mockMvc.perform(get("/api/v1/prices/average?" + PERIOD))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.averagePrice").value(110.0));
    }

    @Test
    void returnsPricesPageStartingFromNewest() throws Exception {
        savePrices();

        mockMvc.perform(get("/api/v1/prices?" + PERIOD + "&page=0&size=2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(2))
                .andExpect(jsonPath("$.items[0].price").value("120.00000000"))
                .andExpect(jsonPath("$.items[0].fetchedAt").value("2026-09-01T00:02:00Z"))
                .andExpect(jsonPath("$.page").value(0))
                .andExpect(jsonPath("$.size").value(2))
                .andExpect(jsonPath("$.totalElements").value(3))
                .andExpect(jsonPath("$.hasNext").value(true));
    }

    @Test
    void returnsTrendForPeriod() throws Exception {
        savePrices();

        mockMvc.perform(get("/api/v1/prices/trend?" + PERIOD))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.symbol").value(SYMBOL))
                .andExpect(jsonPath("$.start_date").value("2026-09-01T00:00:00Z"))
                .andExpect(jsonPath("$.end_date").value("2026-09-01T00:02:00Z"))
                .andExpect(jsonPath("$.trend").value("UPWARD"));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "/api/v1/prices/average?from=2026-09-01T00:00:00Z",
            "/api/v1/prices/average?from=yesterday&to=2026-09-01T00:00:00Z",
            "/api/v1/prices/trend?from=2026-09-02T00:00:00Z&to=2026-09-01T00:00:00Z",
            "/api/v1/prices?" + PERIOD + "&page=-1",
            "/api/v1/prices?" + PERIOD + "&size=101"
    })
    void returnsBadRequestForInvalidParameters(String url) throws Exception {
        mockMvc.perform(get(url))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.message").isNotEmpty());
    }

    @ParameterizedTest
    @ValueSource(strings = {"/latest", "/average?" + PERIOD, "/trend?" + PERIOD})
    void returnsNotFoundWhenThereAreNoPrices(String path) throws Exception {
        mockMvc.perform(get("/api/v1/prices" + path))
                .andExpect(status().isNotFound());
    }

    private void stubBinance(ResponseDefinitionBuilder response) {
        binance.stubFor(com.github.tomakehurst.wiremock.client.WireMock
                .get(urlPathEqualTo("/api/v3/avgPrice"))
                .willReturn(response));
    }

    private void savePrices() {
        savePrice("100", "2026-09-01T00:00:00Z");
        savePrice("110", "2026-09-01T00:01:00Z");
        savePrice("120", "2026-09-01T00:02:00Z");
        savePrice("900", "2026-09-01T00:03:00Z");
    }

    private void savePrice(String price, String time) {
        Instant instant = Instant.parse(time);
        priceRepository.save(new Price(SYMBOL, new BigDecimal(price), instant, instant));
    }
}
