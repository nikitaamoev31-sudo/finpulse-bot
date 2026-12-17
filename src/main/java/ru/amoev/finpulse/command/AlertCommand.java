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

    /** «usd ниже среднего за 14 дней на 1%», «btc > avg 7», «евро ниже среднего» */
    private static final Pattern AVERAGE_PATTERN = Pattern.compile(
            "^\\s*([\\p{L}$€₽¥₾£₸]+)\\s*(>=|<=|>|<|выше|ниже|above|below)\\s*(?:средн\\p{L}*|avg|average)"
                    + "\\s*(?:за\\s*)?(\\d{1,2})?\\s*(?:дн\\p{L}*|d)?\\.?\\s*(?:на\\s*)?(?:(\\d{1,2}(?:[.,]\\d+)?)\\s*%)?\\s*$",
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
        Matcher avg = AVERAGE_PATTERN.matcher(args);
        if (avg.matches()) {
            return relative(chatId, rates.resolve(avg.group(1)), direction(avg.group(2)),
                    avg.group(3) == null ? 14 : Integer.parseInt(avg.group(3)),
                    avg.group(4) == null ? BigDecimal.ZERO : Formats.parseAmount(avg.group(4)));
        }
        Matcher m = PATTERN.matcher(args);
        if (!m.matches()) {
            throw new UserInputException(
                    "Формат: /alert валюта > порог (в рублях) или /alert валюта ниже среднего за 14 дней на 1%.\nПримеры: /alert usd > 95, /alert btc ниже 8000000, /alert usd ниже среднего");
        }
        String code = rates.resolve(m.group(1));
        AlertDirection direction = direction(m.group(2));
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

    /** Уведомление относительно среднего: используется и кнопкой из /advice. */
    public BotResponse relative(long chatId, String code, AlertDirection direction, int days, BigDecimal offset) {
        AlertService.CreatedRelative c = alerts.createRelative(chatId, code, direction, days, offset);
        String text = "🔔 Уведомление создано: <b>" + Formats.html(c.alert().describe()) + "</b>\n"
                + "Сейчас: " + Formats.number(c.stats().current()) + " ₽ · среднее за " + days + " дн.: "
                + Formats.number(c.stats().average()) + " ₽ · порог: " + Formats.number(c.target()) + " ₽\n\n"
                + (c.alreadyMet()
                        ? "⚠️ Условие уже выполняется — уведомление придёт при ближайшей проверке."
                        : "Среднее пересчитываю при каждой проверке (каждые " + interval + "). Уведомление сработает один раз.")
                + "\nВсе уведомления — /alerts";
        return BotResponse.text(text);
    }

    static AlertDirection direction(String op) {
        String o = op.toLowerCase(Locale.ROOT);
        return o.startsWith(">") || o.equals("выше") || o.equals("above") ? AlertDirection.ABOVE : AlertDirection.BELOW;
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
                + " &lt; 90</code> — когда опустится ниже 90 ₽\n<code>/alert " + code.toLowerCase(Locale.ROOT)
                + " ниже среднего за 14 дней на 1%</code> — когда станет заметно дешевле обычного");
    }

    private static String humanInterval(long minutes) {
        if (minutes < 60) return minutes + " мин";
        return minutes % 60 == 0 ? (minutes / 60) + " ч" : minutes + " мин";
    }
}
