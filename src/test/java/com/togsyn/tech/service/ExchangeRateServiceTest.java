package com.togsyn.tech.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.web.client.RestTemplate;

import java.math.BigDecimal;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ExchangeRateServiceTest {

    @Mock
    private RestTemplate restTemplate;

    @Test
    void getInrValuePerUnit_ShouldBeEmpty_BeforeAnyRefresh() {
        ExchangeRateService service = new ExchangeRateService(restTemplate);
        assertThat(service.getInrValuePerUnit("USD")).isEmpty();
    }

    @Test
    @SuppressWarnings("unchecked")
    void refreshRates_ShouldInvertRatesAndCacheThem_OnSuccessfulResponse() {
        // open.er-api.com returns "1 INR = X <currency>" — a USD rate of
        // 0.012 means 1 INR = 0.012 USD, i.e. 1 USD = 1/0.012 ≈ 83.33 INR.
        Map<String, Object> response = Map.of(
                "result", "success",
                "rates", Map.of("USD", 0.012, "EUR", 0.011)
        );
        when(restTemplate.getForObject(any(String.class), eq(Map.class))).thenReturn(response);

        ExchangeRateService service = new ExchangeRateService(restTemplate);
        service.refreshRates();

        Optional<BigDecimal> usdRate = service.getInrValuePerUnit("usd"); // lowercase on purpose
        assertThat(usdRate).isPresent();
        assertThat(usdRate.get()).isCloseTo(BigDecimal.valueOf(83.333333), org.assertj.core.data.Offset.offset(BigDecimal.valueOf(0.01)));
    }

    @Test
    @SuppressWarnings("unchecked")
    void refreshRates_ShouldKeepPreviousCache_WhenResponseIsNotSuccess() {
        ExchangeRateService service = new ExchangeRateService(restTemplate);
        when(restTemplate.getForObject(any(String.class), eq(Map.class)))
                .thenReturn(Map.of("result", "success", "rates", Map.of("USD", 0.012)))
                .thenReturn(Map.of("result", "error"));

        service.refreshRates(); // populates cache
        assertThat(service.getInrValuePerUnit("USD")).isPresent();

        service.refreshRates(); // should not wipe the cache
        assertThat(service.getInrValuePerUnit("USD")).isPresent();
    }

    @Test
    @SuppressWarnings("unchecked")
    void refreshRates_ShouldKeepPreviousCache_WhenCallThrows() {
        ExchangeRateService service = new ExchangeRateService(restTemplate);
        when(restTemplate.getForObject(any(String.class), eq(Map.class)))
                .thenReturn(Map.of("result", "success", "rates", Map.of("EUR", 0.011)))
                .thenThrow(new RuntimeException("network error"));

        service.refreshRates();
        assertThat(service.getInrValuePerUnit("EUR")).isPresent();

        service.refreshRates(); // exception shouldn't propagate or clear the cache
        assertThat(service.getInrValuePerUnit("EUR")).isPresent();
    }

    @Test
    void getInrValuePerUnit_ShouldBeEmpty_ForNullCurrencyCode() {
        ExchangeRateService service = new ExchangeRateService(restTemplate);
        assertThat(service.getInrValuePerUnit(null)).isEmpty();
    }
}
