package ru.amoev.finpulse.alert;

import java.math.BigDecimal;
import java.time.Clock;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.amoev.finpulse.common.ApiUnavailableException;
import ru.amoev.finpulse.common.UserInputException;
import ru.amoev.finpulse.config.FinPulseProperties;
import ru.amoev.finpulse.rates.Quote;
import ru.amoev.finpulse.rates.RateService;

@Service
public class AlertService {

    public record Created(PriceAlert alert, Quote current, boolean alreadyMet) {}

    public record Triggered(PriceAlert alert, Quote quote) {}

    private static final Logger log = LoggerFactory.getLogger(AlertService.class);

    private final PriceAlertRepository repository;
    private final RateService rates;
    private final Clock clock;
    private final int maxPerUser;

    public AlertService(PriceAlertRepository repository, RateService rates, Clock clock, FinPulseProperties properties) {
        this.repository = repository;
        this.rates = rates;
        this.clock = clock;
        this.maxPerUser = properties.alerts().maxPerUser();
    }

    @Transactional
    public Created create(long chatId, String code, AlertDirection direction, BigDecimal threshold) {
        if ("RUB".equals(code)) {
            throw new UserInputException("Для рубля уведомление не нужно: курс всегда 1.");
        }
        if (threshold.signum() <= 0) {
            throw new UserInputException("Порог должен быть больше нуля.");
        }
        if (repository.countByChatIdAndActiveTrue(chatId) >= maxPerUser) {
            throw new UserInputException("Можно держать не больше " + maxPerUser
                    + " активных уведомлений. Удалите лишние в /alerts");
        }
        Quote current = rates.quote(code); // заодно проверяем, что валюта существует
        PriceAlert alert = repository.save(new PriceAlert(chatId, code, direction, threshold, clock.instant()));
        return new Created(alert, current, direction.isMet(current.rubPerUnit(), threshold));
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
            for (PriceAlert alert : alerts) {
                if (alert.getDirection().isMet(quote.rubPerUnit(), alert.getThreshold())) {
                    alert.trigger(clock.instant());
                    triggered.add(new Triggered(alert, quote));
                }
            }
        });
        return triggered;
    }
}
