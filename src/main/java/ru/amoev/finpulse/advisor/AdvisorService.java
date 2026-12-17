package ru.amoev.finpulse.advisor;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.amoev.finpulse.common.ApiUnavailableException;
import ru.amoev.finpulse.common.UserInputException;
import ru.amoev.finpulse.rates.Quote;
import ru.amoev.finpulse.rates.RatePoint;
import ru.amoev.finpulse.rates.RateService;

/**
 * Режим советника: сравнивает текущий курс со средним, минимумом и максимумом за 7, 14 и 30 дней.
 * Опирается только на статистику — без прогнозов.
 */
@Service
public class AdvisorService {

    public static final List<Integer> PERIODS = List.of(7, 14, 30);

    public record Analysis(Quote quote, List<RateStats> periods, String historySource) {

        public Optional<RateStats> period(int days) {
            return periods.stream().filter(s -> s.days() == days).findFirst();
        }
    }

    private static final Logger log = LoggerFactory.getLogger(AdvisorService.class);

    private final RateService rates;
    private final RateSnapshotRepository snapshots;

    public AdvisorService(RateService rates, RateSnapshotRepository snapshots) {
        this.rates = rates;
        this.snapshots = snapshots;
    }

    @Transactional(readOnly = true)
    public Analysis analyze(String code) {
        if ("RUB".equals(code)) {
            throw new UserInputException("Рубль к рублю всегда 1 — выберите валюту, например /advice usd");
        }
        Quote quote = rates.quote(code);
        String source = quote.source();
        List<RatePoint> history;
        try {
            history = rates.history(code, 30);
        } catch (ApiUnavailableException | UserInputException e) {
            log.warn("История {} из источника недоступна, беру сохранённые курсы: {}", code, e.getMessage());
            history = savedHistory(code, quote.date().minusDays(30));
            source = "история бота";
        }
        List<RateStats> periods = new ArrayList<>();
        for (int days : PERIODS) {
            LocalDate from = quote.date().minusDays(days);
            List<RatePoint> window = history.stream().filter(p -> !p.date().isBefore(from)).toList();
            if (window.size() >= 2) {
                periods.add(RateStats.of(days, quote.rubPerUnit(), window));
            }
        }
        if (periods.isEmpty()) {
            throw new UserInputException("Пока мало данных по " + code + " для разбора — попробуйте позже.");
        }
        return new Analysis(quote, periods, source);
    }

    /** Статистика одного периода — для уведомлений «ниже среднего за N дней». */
    @Transactional(readOnly = true)
    public RateStats stats(String code, int days) {
        return analyze(code).period(days)
                .orElseThrow(() -> new UserInputException("Нет данных " + code + " за " + days + " дн."));
    }

    /** Курсы, которые бот сохранил сам: по одному значению на дату (последнее). */
    private List<RatePoint> savedHistory(String code, LocalDate from) {
        Map<LocalDate, BigDecimal> byDate = new LinkedHashMap<>();
        snapshots.findByCurrencyCodeAndRateDateGreaterThanEqualOrderByFetchedAt(code, from)
                .forEach(s -> byDate.put(s.getRateDate(), s.getRubPerUnit()));
        return byDate.entrySet().stream().map(e -> new RatePoint(e.getKey(), e.getValue())).toList();
    }
}
