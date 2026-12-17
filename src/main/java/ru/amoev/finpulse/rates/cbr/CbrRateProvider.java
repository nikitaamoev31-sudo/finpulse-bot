package ru.amoev.finpulse.rates.cbr;

import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Supplier;
import java.util.stream.Stream;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import ru.amoev.finpulse.common.ApiUnavailableException;
import ru.amoev.finpulse.common.UserInputException;
import ru.amoev.finpulse.currency.CurrencyCatalog;
import ru.amoev.finpulse.currency.CurrencyKind;
import ru.amoev.finpulse.rates.Quote;
import ru.amoev.finpulse.rates.RatePoint;
import ru.amoev.finpulse.rates.RateProvider;

/**
 * Официальные курсы ЦБ РФ для фиатных валют.
 * Сначала cbr.ru, при его недоступности — зеркало cbr-xml-daily.ru с теми же данными.
 */
@Component
public class CbrRateProvider implements RateProvider {

    /** Длиннее этого периода график по архиву зеркала не строим: слишком много запросов. */
    static final int MAX_MIRROR_HISTORY_DAYS = 90;

    private static final Logger log = LoggerFactory.getLogger(CbrRateProvider.class);

    private final CbrClient client;
    private final CbrMirrorClient mirror;
    private final CurrencyCatalog catalog;

    public CbrRateProvider(CbrClient client, CbrMirrorClient mirror, CurrencyCatalog catalog) {
        this.client = client;
        this.mirror = mirror;
        this.catalog = catalog;
    }

    @Override
    public boolean supports(String code) {
        return catalog.kindOf(code) == CurrencyKind.FIAT;
    }

    @Override
    public Quote quote(String code) {
        return withFallback(() -> {
            CbrDaily latest = client.latest();
            CbrValute valute = latest.find(code).orElseThrow(() -> unknown(code));
            var previous = client.onDate(latest.date().minusDays(1)).find(code).map(CbrValute::rubPerUnit).orElse(null);
            return new Quote(code, valute.name(), valute.rubPerUnit(), previous, latest.date(), "ЦБ РФ");
        }, () -> {
            CbrMirrorClient.MirrorDaily latest = mirror.latest();
            CbrValute valute = latest.daily().find(code).orElseThrow(() -> unknown(code));
            return new Quote(code, valute.name(), valute.rubPerUnit(), latest.previous().get(code),
                    latest.daily().date(), "ЦБ РФ");
        });
    }

    @Override
    public List<RatePoint> history(String code, int days) {
        return withFallback(() -> {
            CbrDaily latest = client.latest();
            CbrValute valute = latest.find(code).orElseThrow(() -> unknown(code));
            return client.dynamic(valute.id(), latest.date().minusDays(days), latest.date());
        }, () -> mirrorHistory(code, days));
    }

    public Set<String> availableCodes() {
        return withFallback(
                () -> new TreeSet<>(client.latest().valutes().keySet()),
                () -> new TreeSet<>(mirror.latest().daily().valutes().keySet()));
    }

    /** История по архиву зеркала: по одному файлу на день, выходные пропускаются. */
    private List<RatePoint> mirrorHistory(String code, int days) {
        if (days > MAX_MIRROR_HISTORY_DAYS) {
            throw new UserInputException("Сейчас сайт ЦБ не отвечает, поэтому график доступен максимум за "
                    + MAX_MIRROR_HISTORY_DAYS + " дней: /chart " + code.toLowerCase() + " 90");
        }
        CbrMirrorClient.MirrorDaily latest = mirror.latest();
        latest.daily().find(code).orElseThrow(() -> unknown(code));
        LocalDate end = latest.daily().date();
        return Stream.iterate(end.minusDays(days), d -> !d.isAfter(end), d -> d.plusDays(1))
                .parallel()
                .map(date -> archivePoint(date, code))
                .filter(Objects::nonNull)
                .distinct()
                .sorted(Comparator.comparing(RatePoint::date))
                .toList();
    }

    private RatePoint archivePoint(LocalDate date, String code) {
        try {
            CbrDaily daily = mirror.onDate(date).daily();
            Optional<CbrValute> valute = daily.find(code);
            return valute.map(v -> new RatePoint(daily.date(), v.rubPerUnit())).orElse(null);
        } catch (ApiUnavailableException e) {
            return null; // выходной или пропуск в архиве
        }
    }

    private <T> T withFallback(Supplier<T> primary, Supplier<T> fallback) {
        try {
            return primary.get();
        } catch (ApiUnavailableException e) {
            log.warn("cbr.ru недоступен, использую зеркало cbr-xml-daily.ru: {}", e.getMessage());
            return fallback.get();
        }
    }

    private static UserInputException unknown(String code) {
        return new UserInputException("ЦБ РФ не публикует курс «" + code + "». Список валют — /currencies");
    }
}
