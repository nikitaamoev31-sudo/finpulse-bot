package ru.amoev.finpulse.command;

import java.math.BigDecimal;
import org.springframework.stereotype.Component;
import ru.amoev.finpulse.alert.AlertDirection;
import ru.amoev.finpulse.rates.RateService;

/** Кнопка «Сообщить, когда ниже среднего» под разбором курса. */
@Component
public class AdviceAlertCallback implements CallbackHandler {

    private final AlertCommand alertCommand;
    private final RateService rates;

    public AdviceAlertCallback(AlertCommand alertCommand, RateService rates) {
        this.alertCommand = alertCommand;
        this.rates = rates;
    }

    @Override
    public String callbackPrefix() {
        return "advalert";
    }

    @Override
    public BotResponse handleCallback(long chatId, String payload) {
        String[] p = AdviceCommand.parseAlertPayload(payload);
        return alertCommand.relative(chatId, rates.resolve(p[0]), AlertDirection.valueOf(p[1]),
                Integer.parseInt(p[2]), BigDecimal.ZERO);
    }
}
