package ru.amoev.finpulse.advisor;

import java.time.Clock;
import java.util.LinkedHashSet;
import java.util.Set;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import ru.amoev.finpulse.alert.PriceAlert;
import ru.amoev.finpulse.alert.PriceAlertRepository;
import ru.amoev.finpulse.common.ApiUnavailableException;
import ru.amoev.finpulse.common.UserInputException;
import ru.amoev.finpulse.config.FinPulseProperties;
import ru.amoev.finpulse.currency.CurrencyCatalog;
import ru.amoev.finpulse.currency.CurrencyKind;
import ru.amoev.finpulse.rates.Quote;
import ru.amoev.finpulse.rates.RateService;

/**
 * Раз в час сохраняет курсы основных валют и валют из уведомлений.
 * Курс ЦБ пишется один раз на дату, цена криптовалюты — при каждом запуске.
 */
@Component
public class SnapshotRecorder {

    private static final Logger log = LoggerFactory.getLogger(SnapshotRecorder.class);

    private final RateService rates;
    private final RateSnapshotRepository snapshots;
    private final PriceAlertRepository alerts;
    private final CurrencyCatalog catalog;
    private final FinPulseProperties properties;
    private final Clock clock;

    public SnapshotRecorder(RateService rates, RateSnapshotRepository snapshots, PriceAlertRepository alerts,
            CurrencyCatalog catalog, FinPulseProperties properties, Clock clock) {
        this.rates = rates;
        this.snapshots = snapshots;
        this.alerts = alerts;
        this.catalog = catalog;
        this.properties = properties;
        this.clock = clock;
    }

    @Scheduled(fixedDelayString = "${finpulse.snapshots.interval}", initialDelayString = "PT1M")
    @Transactional
    public int record() {
        Set<String> codes = new LinkedHashSet<>(properties.rates().defaultCodes());
        alerts.findByActiveTrue().stream().map(PriceAlert::getCurrencyCode).forEach(codes::add);
        codes.remove("RUB");
        int saved = 0;
        for (String code : codes) {
            try {
                Quote q = rates.quote(code);
                boolean fiat = catalog.kindOf(code) == CurrencyKind.FIAT;
                if (fiat && snapshots.existsByCurrencyCodeAndRateDate(code, q.date())) {
                    continue;
                }
                snapshots.save(new RateSnapshot(code, q.rubPerUnit(), q.date(), q.source(), clock.instant()));
                saved++;
            } catch (ApiUnavailableException | UserInputException e) {
                log.warn("Не удалось сохранить курс {}: {}", code, e.getMessage());
            }
        }
        if (saved > 0) {
            log.info("Сохранено курсов в историю: {}", saved);
        }
        return saved;
    }
}
