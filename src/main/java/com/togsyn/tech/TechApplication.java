package com.togsyn.tech;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

// Required for @Scheduled to actually run anywhere in the app — it wasn't
// enabled anywhere before this, so RateLimitService's cleanup task and
// ExchangeRateService's daily refresh were both silently inert.
@SpringBootApplication
@EnableScheduling
public class TechApplication {

    public static void main(String[] args) {
        SpringApplication.run(TechApplication.class, args);
    }
}
