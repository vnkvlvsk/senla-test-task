package com.example.priceservice.client;

import com.example.priceservice.config.BinanceProperties;
import com.example.priceservice.config.RestClientConfig;
import com.example.priceservice.exception.BinanceRateLimitException;
import com.github.tomakehurst.wiremock.client.ResponseDefinitionBuilder;
import com.github.tomakehurst.wiremock.junit5.WireMockExtension;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.HttpServerErrorException;
import org.springframework.web.client.RestClient;

import java.math.BigDecimal;
import java.time.Duration;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.equalTo;
import static com.github.tomakehurst.wiremock.client.WireMock.get;
import static com.github.tomakehurst.wiremock.client.WireMock.getRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.okJson;
import static com.github.tomakehurst.wiremock.client.WireMock.urlPathEqualTo;
import static com.github.tomakehurst.wiremock.core.WireMockConfiguration.wireMockConfig;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.catchThrowableOfType;

class BinanceClientTest {

    private static final String SYMBOL = "BNBUSDT";
    private static final String PATH = "/api/v3/avgPrice";

    @RegisterExtension
    static WireMockExtension binance = WireMockExtension.newInstance()
            .options(wireMockConfig().dynamicPort())
            .build();

    private BinanceClient binanceClient;

    @BeforeEach
    void setUp() {
        BinanceProperties properties = new BinanceProperties(binance.baseUrl(), SYMBOL,
                Duration.ofSeconds(1), Duration.ofSeconds(1));
        RestClient restClient = new RestClientConfig().binanceRestClient(RestClient.builder(), properties);
        binanceClient = new BinanceClient(restClient);
    }

    @Test
    void returnsPrice() {
        stubResponse(okJson("{\"mins\":5,\"price\":\"451.69066491\",\"closeTime\":1798012975726}"));

        AvgPriceResponse response = binanceClient.getAvgPrice(SYMBOL);

        assertThat(response.price()).isEqualTo(new BigDecimal("451.69066491"));
        assertThat(response.closeTime()).isEqualTo(1798012975726L);
        binance.verify(getRequestedFor(urlPathEqualTo(PATH)).withQueryParam("symbol", equalTo(SYMBOL)));
    }

    @Test
    void throwsOnServerError() {
        stubResponse(aResponse().withStatus(503));

        assertThatThrownBy(() -> binanceClient.getAvgPrice(SYMBOL)).isInstanceOf(HttpServerErrorException.class);
    }

    @ParameterizedTest
    @ValueSource(ints = {418, 429})
    void readsRetryAfterOnRateLimit(int status) {
        stubResponse(aResponse().withStatus(status).withHeader("Retry-After", "120"));

        BinanceRateLimitException exception = catchThrowableOfType(BinanceRateLimitException.class,
                () -> binanceClient.getAvgPrice(SYMBOL));

        assertThat(exception.getRetryAfter()).isEqualTo(Duration.ofSeconds(120));
    }

    @Test
    void throwsOnInvalidSymbol() {
        stubResponse(aResponse().withStatus(400).withBody("{\"code\":-1121,\"msg\":\"Invalid symbol.\"}"));

        assertThatThrownBy(() -> binanceClient.getAvgPrice(SYMBOL))
                .isInstanceOf(HttpClientErrorException.class)
                .hasMessageContaining("Invalid symbol");
    }

    private void stubResponse(ResponseDefinitionBuilder response) {
        binance.stubFor(get(urlPathEqualTo(PATH)).willReturn(response));
    }
}
