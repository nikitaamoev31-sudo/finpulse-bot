package ru.amoev.finpulse.command;

import java.math.BigDecimal;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import ru.amoev.finpulse.alert.AlertDirection;
import ru.amoev.finpulse.alert.AlertService;
import ru.amoev.finpulse.common.Formats;
import ru.amoev.finpulse.common.UserInputException;
import ru.amoev.finpulse.config.FinPulseProperties;
import ru.amoev.finpulse.rates.RateService;

@Component
@Order(4)
public class AlertCommand implements Command, CallbackHandler {

    /** «usd > 95», «btc ниже 8000000», «евро >= 100,5» */
    private static final Pattern PATTERN = Pattern.compile(
            "^\\s*([\\p{L}$€₽¥₾£₸]+)\\s*(>=|<=|>|<|выше|ниже|above|below)\\s*(\\d[\\d\\s _]*(?:[.,]\\d+)?)\\s*₽?\\s*$",
            Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);

    private final AlertService alerts;
    private final RateService rates;
    private final String interval;

    public AlertCommand(AlertService alerts, RateService rates, FinPulseProperties properties) {
        this.alerts = alerts;
        this.rates = rates;
        this.interval = humanInterval(properties.alerts().checkInterval().toMinutes());
    }

    @Override
    public String name() {
        return "alert";
    }

    @Override
    public List<String> aliases() {
        return List.of("уведомление", "алерт");
    }

    @Override
    public String description() {
        return "сообщу, когда курс пересечёт порог";
    }

    @Override
    public String example() {
        return "/alert usd > 95";
    }

    @Override
    public BotResponse handle(long chatId, String args) {
        Matcher m = PATTERN.matcher(args);
        if (!m.matches()) {
            throw new UserInputException(
                    "Формат: /alert валюта > порог или < порог, в рублях.\nПримеры: /alert usd > 95, /alert btc ниже 8000000");
        }
        String code = rates.resolve(m.group(1));
        String op = m.group(2).toLowerCase(Locale.ROOT);
        AlertDirection direction = op.startsWith(">") || op.equals("выше") || op.equals("above")
                ? AlertDirection.ABOVE
                : AlertDirection.BELOW;
        BigDecimal threshold = Formats.parseAmount(m.group(3));

        AlertService.Created created = alerts.create(chatId, code, direction, threshold);
        String text = "🔔 Уведомление создано: <b>" + code + " " + direction.sign() + " " + Formats.number(threshold)
                + " ₽</b>\n"
                + "Сейчас: " + Formats.number(created.current().rubPerUnit()) + " ₽ (" + created.current().source() + ")\n\n"
                + (created.alreadyMet()
                        ? "⚠️ Условие уже выполняется — уведомление придёт при ближайшей проверке."
                        : "Проверяю курс каждые " + interval + ". Уведомление сработает один раз.")
                + "\nВсе уведомления — /alerts";
        return BotResponse.text(text);
    }

    @Override
    public String callbackPrefix() {
        return "alerthint";
    }

    @Override
    public BotResponse handleCallback(long chatId, String payload) {
        String code = rates.resolve(payload);
        return BotResponse.text("Отправьте, например:\n<code>/alert " + code.toLowerCase(Locale.ROOT)
                + " &gt; 100</code> — когда курс станет выше 100 ₽\n<code>/alert " + code.toLowerCase(Locale.ROOT)
                + " &lt; 90</code> — когда опустится ниже 90 ₽");
    }

    private static String humanInterval(long minutes) {
        if (minutes < 60) return minutes + " мин";
        return minutes % 60 == 0 ? (minutes / 60) + " ч" : minutes + " мин";
    }
}
