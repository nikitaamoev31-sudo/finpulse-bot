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
        RateLimit rateLimit,
        Snapshots snapshots) {

    public record Telegram(boolean enabled, String token, String username) {}

    /** {@code mirrorUrl} — зеркало cbr-xml-daily.ru на случай, если ЦБ не отвечает. */
    public record Cbr(String baseUrl, String mirrorUrl) {}

    public record CoinGecko(String baseUrl, String apiKey) {}

    public record Http(Duration connectTimeout, Duration readTimeout) {}

    public record Rates(List<String> defaultCodes) {}

    public record Alerts(int maxPerUser, Duration checkInterval) {}

    public record RateLimit(int requestsPerMinute) {}

    public record Snapshots(java.time.Duration interval) {}
}
