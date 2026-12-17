package ru.amoev.finpulse.rates.cbr;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.math.BigDecimal;
import java.math.MathContext;
import java.net.URI;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Component;
import ru.amoev.finpulse.common.ApiUnavailableException;
import ru.amoev.finpulse.common.HttpFetcher;
import ru.amoev.finpulse.config.FinPulseProperties;

/**
 * Зеркало курсов ЦБ cbr-xml-daily.ru (те же данные ЦБ в JSON).
 * Используется, когда cbr.ru не отвечает — например, из-за ограничений по стране.
 */
@Component
public class CbrMirrorClient {

    /** Курсы на дату и курс на предыдущую дату установления. */
    public record MirrorDaily(CbrDaily daily, Map<String, BigDecimal> previous) {}

    private static final DateTimeFormatter ARCHIVE = DateTimeFormatter.ofPattern("yyyy/MM/dd");

    private final HttpFetcher http;
    private final ObjectMapper mapper;
    private final String baseUrl;

    public CbrMirrorClient(HttpFetcher http, ObjectMapper mapper, FinPulseProperties properties) {
        this.http = http;
        this.mapper = mapper;
        this.baseUrl = properties.cbr().mirrorUrl();
    }

    @Cacheable(cacheNames = "cbrDaily", key = "'mirror:latest'")
    public MirrorDaily latest() {
        return parse(http.get(URI.create(baseUrl + "/daily_json.js")));
    }

    /** Архив есть только на даты, когда ЦБ устанавливал курс; в выходные — ошибка. */
    @Cacheable(cacheNames = "cbrDaily", key = "'mirror:' + #date")
    public MirrorDaily onDate(LocalDate date) {
        return parse(http.get(URI.create(baseUrl + "/archive/" + date.format(ARCHIVE) + "/daily_json.js")));
    }

    private MirrorDaily parse(byte[] body) {
        JsonNode root;
        try {
            root = mapper.readTree(body);
        } catch (IOException e) {
            throw new ApiUnavailableException("Зеркало ЦБ вернуло некорректный JSON", e);
        }
        JsonNode valuteNode = root.path("Valute");
        if (!root.hasNonNull("Date") || !valuteNode.isObject() || valuteNode.isEmpty()) {
            throw new ApiUnavailableException("Зеркало ЦБ вернуло пустой список курсов");
        }
        LocalDate date = OffsetDateTime.parse(root.get("Date").asText()).toLocalDate();
        Map<String, CbrValute> valutes = new LinkedHashMap<>();
        Map<String, BigDecimal> previous = new LinkedHashMap<>();
        for (Iterator<JsonNode> it = valuteNode.elements(); it.hasNext(); ) {
            JsonNode v = it.next();
            String code = v.path("CharCode").asText();
            BigDecimal nominal = v.path("Nominal").decimalValue();
            valutes.put(code, new CbrValute(v.path("ID").asText(), code, v.path("Name").asText(),
                    v.path("Value").decimalValue().divide(nominal, MathContext.DECIMAL64)));
            if (v.hasNonNull("Previous")) {
                previous.put(code, v.get("Previous").decimalValue().divide(nominal, MathContext.DECIMAL64));
            }
        }
        return new MirrorDaily(new CbrDaily(date, valutes), previous);
    }
}
