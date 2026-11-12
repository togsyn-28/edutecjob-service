package com.togsyn.tech.service;

import jakarta.annotation.PostConstruct;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

// Live INR-based exchange rates for foreign-currency unlock pricing (see
// ViewPricingCalculator). Refreshed daily rather than fetched per-request —
// FX rates don't move fast enough to justify a network call on every
// contact-unlock/resume-download, and this keeps pricing responsive even if
// the rate provider is briefly unavailable (last-known-good rates stay
// cached; callers fall back further to the static snapshot table in
// ProfileViewPricingProperties if this cache has never been populated).
@Slf4j
@Service
public class ExchangeRateService {

    private static final String RATES_URL = "https://open.er-api.com/v6/latest/INR";

    private final RestTemplate restTemplate;

    private volatile Map<String, BigDecimal> inrValuePerUnit = Map.of();

    public ExchangeRateService(RestTemplate restTemplate) {
        this.restTemplate = restTemplate;
    }

    @PostConstruct
    public void init() {
        refreshRates();
    }

    @Scheduled(fixedRate = 24L * 60 * 60 * 1000, initialDelay = 24L * 60 * 60 * 1000)
    public void refreshRates() {
        try {
            @SuppressWarnings("unchecked")
            Map<String, Object> response = restTemplate.getForObject(RATES_URL, Map.class);
            if (response == null || !"success".equals(response.get("result"))) {
                log.warn("Exchange rate refresh returned an unexpected response, keeping previously cached rates: {}", response);
                return;
            }
            @SuppressWarnings("unchecked")
            Map<String, Number> rawRates = (Map<String, Number>) response.get("rates");
            if (rawRates == null || rawRates.isEmpty()) {
                log.warn("Exchange rate refresh returned no rates, keeping previously cached rates");
                return;
            }

            Map<String, BigDecimal> inverted = new HashMap<>();
            for (Map.Entry<String, Number> entry : rawRates.entrySet()) {
                double inrToCurrency = entry.getValue().doubleValue();
                if (inrToCurrency > 0) {
                    // rawRates is "1 INR = X <currency>" — invert to "1 <currency> = ? INR"
                    inverted.put(entry.getKey(), BigDecimal.ONE.divide(BigDecimal.valueOf(inrToCurrency), 6, RoundingMode.HALF_UP));
                }
            }
            this.inrValuePerUnit = inverted;
            log.info("Refreshed live exchange rates for {} currencies", inverted.size());
        } catch (Exception ex) {
            log.warn("Failed to refresh exchange rates — keeping previously cached rates", ex);
        }
    }

    /** INR value of 1 unit of the given currency, if a live rate is cached for it. */
    public Optional<BigDecimal> getInrValuePerUnit(String currencyCode) {
        if (currencyCode == null) {
            return Optional.empty();
        }
        return Optional.ofNullable(inrValuePerUnit.get(currencyCode.toUpperCase()));
    }
}
