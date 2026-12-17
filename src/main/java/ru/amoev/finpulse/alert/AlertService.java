package ru.amoev.finpulse.alert;

import java.math.BigDecimal;
import java.time.Clock;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.amoev.finpulse.advisor.AdvisorService;
import ru.amoev.finpulse.advisor.RateStats;
import ru.amoev.finpulse.common.ApiUnavailableException;
import ru.amoev.finpulse.common.UserInputException;
import ru.amoev.finpulse.config.FinPulseProperties;
import ru.amoev.finpulse.rates.Quote;
import ru.amoev.finpulse.rates.RateService;

@Service
public class AlertService {

    public record Created(PriceAlert alert, Quote current, boolean alreadyMet) {}

    /** {@code target} — порог, который сработал (для AVERAGE — рассчитанный от среднего). */
    public record Triggered(PriceAlert alert, Quote quote, BigDecimal target, BigDecimal average) {}

    private static final Logger log = LoggerFactory.getLogger(AlertService.class);

    private final PriceAlertRepository repository;
    private final RateService rates;
    private final AdvisorService advisor;
    private final Clock clock;
    private final int maxPerUser;

    public AlertService(PriceAlertRepository repository, RateService rates, AdvisorService advisor, Clock clock,
            FinPulseProperties properties) {
        this.repository = repository;
        this.rates = rates;
        this.advisor = advisor;
        this.clock = clock;
        this.maxPerUser = properties.alerts().maxPerUser();
    }

    @Transactional
    public Created create(long chatId, String code, AlertDirection direction, BigDecimal threshold) {
        if (threshold.signum() <= 0) {
            throw new UserInputException("Порог должен быть больше нуля.");
        }
        checkLimit(chatId, code);
        Quote current = rates.quote(code); // заодно проверяем, что валюта существует
        PriceAlert alert = repository.save(new PriceAlert(chatId, code, direction, threshold, clock.instant()));
        return new Created(alert, current, direction.isMet(current.rubPerUnit(), threshold));
    }

    public record CreatedRelative(PriceAlert alert, RateStats stats, BigDecimal target, boolean alreadyMet) {}

    /** Уведомление «курс ниже/выше среднего за N дней на X%». */
    @Transactional
    public CreatedRelative createRelative(long chatId, String code, AlertDirection direction, int periodDays,
            BigDecimal offsetPercent) {
        if (!AdvisorService.PERIODS.contains(periodDays)) {
            throw new UserInputException("Период среднего — 7, 14 или 30 дней.");
        }
        if (offsetPercent.signum() < 0 || offsetPercent.compareTo(BigDecimal.valueOf(50)) > 0) {
            throw new UserInputException("Отклонение от среднего — от 0 до 50%.");
        }
        checkLimit(chatId, code);
        RateStats stats = advisor.stats(code, periodDays);
        PriceAlert alert = repository.save(
                PriceAlert.relativeToAverage(chatId, code, direction, periodDays, offsetPercent, clock.instant()));
        BigDecimal target = alert.targetFor(stats.average());
        return new CreatedRelative(alert, stats, target, direction.isMet(stats.current(), target));
    }

    private void checkLimit(long chatId, String code) {
        if ("RUB".equals(code)) {
            throw new UserInputException("Для рубля уведомление не нужно: курс всегда 1.");
        }
        if (repository.countByChatIdAndActiveTrue(chatId) >= maxPerUser) {
            throw new UserInputException("Можно держать не больше " + maxPerUser
                    + " активных уведомлений. Удалите лишние в /alerts");
        }
    }

    @Transactional(readOnly = true)
    public List<PriceAlert> active(long chatId) {
        return repository.findByChatIdAndActiveTrueOrderById(chatId);
    }

    /** Удаляет только своё уведомление — чужой id просто не найдётся. */
    @Transactional
    public PriceAlert delete(long chatId, long alertId) {
        PriceAlert alert = repository.findByIdAndChatId(alertId, chatId)
                .orElseThrow(() -> new UserInputException("Уведомление не найдено — возможно, оно уже сработало."));
        repository.delete(alert);
        return alert;
    }

    /**
     * Проверяет все активные уведомления. Курс каждой валюты запрашивается один раз;
     * если источник недоступен, уведомления этой валюты ждут следующей проверки.
     */
    @Transactional
    public List<Triggered> checkAll() {
        Map<String, List<PriceAlert>> byCurrency = repository.findByActiveTrue().stream()
                .collect(Collectors.groupingBy(PriceAlert::getCurrencyCode, LinkedHashMap::new, Collectors.toList()));
        List<Triggered> triggered = new ArrayList<>();
        byCurrency.forEach((code, alerts) -> {
            Quote quote;
            try {
                quote = rates.quote(code);
            } catch (ApiUnavailableException | UserInputException e) {
                log.warn("Не удалось проверить уведомления по {}: {}", code, e.getMessage());
                return;
            }
            Map<Integer, RateStats> statsByPeriod = new HashMap<>();
            for (PriceAlert alert : alerts) {
                BigDecimal target;
                BigDecimal average = null;
                if (alert.getMode() == AlertMode.AVERAGE) {
                    RateStats stats;
                    try {
                        stats = statsByPeriod.computeIfAbsent(alert.getPeriodDays(), d -> advisor.stats(code, d));
                    } catch (ApiUnavailableException | UserInputException e) {
                        log.warn("Нет статистики {} за {} дн.: {}", code, alert.getPeriodDays(), e.getMessage());
                        continue;
                    }
                    average = stats.average();
                    target = alert.targetFor(average);
                } else {
                    target = alert.getThreshold();
                }
                if (alert.getDirection().isMet(quote.rubPerUnit(), target)) {
                    alert.trigger(clock.instant());
                    triggered.add(new Triggered(alert, quote, target, average));
                }
            }
        });
        return triggered;
    }
}
