package ru.amoev.finpulse.rates.cbr;

import java.net.URI;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Component;
import ru.amoev.finpulse.common.HttpFetcher;
import ru.amoev.finpulse.config.FinPulseProperties;
import ru.amoev.finpulse.rates.RatePoint;

/** HTTP-доступ к открытому API ЦБ РФ с кэшем: курсы меняются раз в день. */
@Component
public class CbrClient {

    private static final DateTimeFormatter REQUEST_DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private final HttpFetcher http;
    private final String baseUrl;

    public CbrClient(HttpFetcher http, FinPulseProperties properties) {
        this.http = http;
        this.baseUrl = properties.cbr().baseUrl();
    }

    @Cacheable(cacheNames = "cbrDaily", key = "'latest'")
    public CbrDaily latest() {
        return CbrXmlParser.parseDaily(http.get(URI.create(baseUrl + "/XML_daily.asp")));
    }

    /** ЦБ возвращает последний курс, установленный не позже указанной даты. */
    @Cacheable(cacheNames = "cbrDaily", key = "#date")
    public CbrDaily onDate(LocalDate date) {
        return CbrXmlParser.parseDaily(
                http.get(URI.create(baseUrl + "/XML_daily.asp?date_req=" + date.format(REQUEST_DATE))));
    }

    @Cacheable(cacheNames = "cbrDynamic", key = "#valuteId + ':' + #from + ':' + #to")
    public List<RatePoint> dynamic(String valuteId, LocalDate from, LocalDate to) {
        String url = baseUrl + "/XML_dynamic.asp?date_req1=" + from.format(REQUEST_DATE)
                + "&date_req2=" + to.format(REQUEST_DATE) + "&VAL_NM_RQ=" + valuteId;
        return CbrXmlParser.parseDynamic(http.get(URI.create(url)));
    }
}
