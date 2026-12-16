package ru.amoev.finpulse.rates.crypto;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.math.BigDecimal;
import java.net.URI;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Component;
import ru.amoev.finpulse.common.ApiUnavailableException;
import ru.amoev.finpulse.common.HttpFetcher;
import ru.amoev.finpulse.config.FinPulseProperties;
import ru.amoev.finpulse.rates.RatePoint;

/** CoinGecko API: https://docs.coingecko.com/reference/simple-price */
@Component
public class CoinGeckoClient {

    public record CoinPrice(BigDecimal rub, BigDecimal change24hPercent) {}

    private final HttpFetcher http;
    private final ObjectMapper mapper;
    private final String baseUrl;
    private final Map<String, String> headers;

    public CoinGeckoClient(HttpFetcher http, ObjectMapper mapper, FinPulseProperties properties) {
        this.http = http;
        this.mapper = mapper;
        this.baseUrl = properties.coingecko().baseUrl();
        String key = properties.coingecko().apiKey();
        this.headers = key == null || key.isBlank() ? Map.of() : Map.of("x-cg-demo-api-key", key);
    }

    @Cacheable(cacheNames = "cryptoQuotes", key = "#coinId")
    public CoinPrice price(String coinId) {
        JsonNode coin = read(baseUrl + "/simple/price?ids=" + coinId
                + "&vs_currencies=rub&include_24hr_change=true").path(coinId);
        if (!coin.has("rub")) {
            throw new ApiUnavailableException("CoinGecko не вернул цену " + coinId);
        }
        BigDecimal change = coin.hasNonNull("rub_24h_change") ? coin.get("rub_24h_change").decimalValue() : null;
        return new CoinPrice(coin.get("rub").decimalValue(), change);
    }

    @Cacheable(cacheNames = "cryptoHistory", key = "#coinId + ':' + #days")
    public List<RatePoint> history(String coinId, int days) {
        JsonNode prices = read(baseUrl + "/coins/" + coinId + "/market_chart?vs_currency=rub&days=" + days
                + "&interval=daily").path("prices");
        if (!prices.isArray() || prices.isEmpty()) {
            throw new ApiUnavailableException("CoinGecko не вернул историю " + coinId);
        }
        // Последняя точка — текущая цена в течение дня; оставляем по одной точке на дату
        Map<LocalDate, BigDecimal> byDate = new LinkedHashMap<>();
        for (JsonNode p : prices) {
            LocalDate date = Instant.ofEpochMilli(p.get(0).asLong()).atZone(ZoneOffset.UTC).toLocalDate();
            byDate.put(date, p.get(1).decimalValue());
        }
        List<RatePoint> points = new ArrayList<>();
        byDate.forEach((date, price) -> points.add(new RatePoint(date, price)));
        return points;
    }

    private JsonNode read(String url) {
        byte[] body = http.get(URI.create(url), headers);
        try {
            return mapper.readTree(body);
        } catch (IOException e) {
            throw new ApiUnavailableException("CoinGecko вернул некорректный JSON", e);
        }
    }
}
