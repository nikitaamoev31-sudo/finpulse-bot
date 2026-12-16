package ru.amoev.finpulse.config;

import java.time.Duration;
import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "finpulse")
public record FinPulseProperties(
        Telegram telegram,
        Cbr cbr,
        CoinGecko coingecko,
        Http http,
        Rates rates,
        Alerts alerts,
        RateLimit rateLimit) {

    public record Telegram(boolean enabled, String token, String username) {}

    public record Cbr(String baseUrl) {}

    public record CoinGecko(String baseUrl, String apiKey) {}

    public record Http(Duration connectTimeout, Duration readTimeout) {}

    public record Rates(List<String> defaultCodes) {}

    public record Alerts(int maxPerUser, Duration checkInterval) {}

    public record RateLimit(int requestsPerMinute) {}
}
