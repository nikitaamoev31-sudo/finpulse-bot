package ru.amoev.finpulse.alert;

import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import ru.amoev.finpulse.common.Formats;

@Component
public class AlertScheduler {

    private static final Logger log = LoggerFactory.getLogger(AlertScheduler.class);

    private final AlertService alerts;
    private final ObjectProvider<AlertNotifier> notifier;

    /** Без Telegram (например, в тестах) уведомления только пишутся в лог. */
    public AlertScheduler(AlertService alerts, ObjectProvider<AlertNotifier> notifier) {
        this.alerts = alerts;
        this.notifier = notifier;
    }

    @Scheduled(fixedDelayString = "${finpulse.alerts.check-interval}", initialDelayString = "PT30S")
    public void run() {
        List<AlertService.Triggered> triggered = alerts.checkAll();
        for (AlertService.Triggered t : triggered) {
            AlertNotifier target = notifier.getIfAvailable();
            if (target == null) {
                log.info("Уведомление для чата {}: {}", t.alert().getChatId(), message(t));
                continue;
            }
            try {
                target.notify(t.alert().getChatId(), message(t));
            } catch (RuntimeException e) {
                log.warn("Не удалось отправить уведомление в чат {}", t.alert().getChatId(), e);
            }
        }
        if (!triggered.isEmpty()) {
            log.info("Сработало уведомлений: {}", triggered.size());
        }
    }

    static String message(AlertService.Triggered t) {
        PriceAlert a = t.alert();
        String now = "Сейчас: <b>" + Formats.number(t.quote().rubPerUnit()) + " ₽</b> (" + t.quote().source() + ")";
        if (a.getMode() == AlertMode.AVERAGE) {
            return "🔔 <b>" + a.getCurrencyCode() + "</b>: курс " + (a.getDirection() == AlertDirection.BELOW ? "ниже" : "выше")
                    + " среднего за " + a.getPeriodDays() + " дн.\n"
                    + now + "\nСреднее: " + Formats.number(t.average()) + " ₽, порог: " + Formats.number(t.target()) + " ₽\n\n"
                    + "Разбор курса: /advice " + a.getCurrencyCode().toLowerCase();
        }
        return "🔔 <b>" + a.getCurrencyCode() + "</b> достиг порога " + a.getDirection().sign() + " "
                + Formats.number(t.target()) + " ₽\n" + now + "\n\n"
                + "Разбор курса: /advice " + a.getCurrencyCode().toLowerCase();
    }
}
