package ru.amoev.finpulse.command;

import java.math.BigDecimal;
import java.util.List;
import java.util.Locale;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import ru.amoev.finpulse.advisor.AdvisorService;
import ru.amoev.finpulse.advisor.RateStats;
import ru.amoev.finpulse.common.Formats;
import ru.amoev.finpulse.common.UserInputException;
import ru.amoev.finpulse.rates.RateService;

/** Разбор курса: где он сейчас относительно среднего, минимума и максимума за 7/14/30 дней. */
@Component
@Order(2)
public class AdviceCommand implements Command, CallbackHandler {

    static final String DISCLAIMER =
            "ℹ️ Это статистика по прошлым курсам, а не инвестиционная рекомендация: прошлое не гарантирует будущего.";

    private final AdvisorService advisor;
    private final RateService rates;

    public AdviceCommand(AdvisorService advisor, RateService rates) {
        this.advisor = advisor;
        this.rates = rates;
    }

    @Override
    public String name() {
        return "advice";
    }

    @Override
    public List<String> aliases() {
        return List.of("анализ", "совет", "советник");
    }

    @Override
    public String description() {
        return "разбор курса: среднее, мин/макс за 7/14/30 дней";
    }

    @Override
    public String example() {
        return "/advice usd";
    }

    @Override
    public BotResponse handle(long chatId, String args) {
        String token = args.isBlank() ? "USD" : args.trim().split("\\s+")[0];
        return advice(rates.resolve(token));
    }

    @Override
    public String callbackPrefix() {
        return "advice";
    }

    @Override
    public BotResponse handleCallback(long chatId, String payload) {
        return advice(rates.resolve(payload));
    }

    BotResponse advice(String code) {
        AdvisorService.Analysis a = advisor.analyze(code);
        StringBuilder sb = new StringBuilder();
        sb.append("📊 <b>").append(code).append("/RUB — разбор курса</b>\n");
        sb.append("Сейчас: <b>").append(Formats.number(a.quote().rubPerUnit())).append(" ₽</b> (")
                .append(a.quote().source()).append(", ").append(a.quote().date().format(Formats.DATE)).append(")\n\n");
        for (RateStats s : a.periods()) {
            sb.append("<b>").append(s.days()).append(" дн.</b>: среднее ").append(Formats.number(s.average()))
                    .append(" · мин ").append(Formats.number(s.min()))
                    .append(" · макс ").append(Formats.number(s.max())).append('\n')
                    .append("   ").append(relation(s.deviationPercent())).append(", ").append(s.zone()).append('\n');
        }
        sb.append('\n').append(summary(code, a)).append("\n\n").append(DISCLAIMER);
        if (!a.historySource().equals(a.quote().source())) {
            sb.append("\nИстория — из сохранённых ботом курсов.");
        }

        return BotResponse.text(sb.toString()).withButtons(List.of(
                List.of(new BotResponse.Button("🔔 Сообщить, когда ниже среднего за 14 дн.",
                        "advalert:" + code + ":BELOW:14")),
                List.of(new BotResponse.Button("📈 График 30 дн.", "chart:" + code + ":30"))));
    }

    /** «ниже среднего на 1,40%» */
    static String relation(BigDecimal deviation) {
        BigDecimal abs = deviation.abs();
        if (abs.compareTo(new BigDecimal("0.1")) < 0) {
            return "почти равен среднему";
        }
        String pct = Formats.percent(abs).substring(1); // без знака
        return (deviation.signum() < 0 ? "ниже среднего на " : "выше среднего на ") + pct;
    }

    /** Итог по 14 и 30 дням — фактами, без прогноза. */
    static String summary(String code, AdvisorService.Analysis a) {
        RateStats base = a.period(14).or(() -> a.period(30)).orElse(a.periods().get(a.periods().size() - 1));
        RateStats month = a.period(30).orElse(base);
        String lower = code.toLowerCase(Locale.ROOT);
        if (base.deviationPercent().signum() < 0 && month.positionPercent() < 34) {
            return "Итог: курс " + relation(base.deviationPercent()) + " за " + base.days()
                    + " дн. и " + month.zone() + " за " + month.days() + " дн. — по статистике периода "
                    + code + " сейчас стоит относительно недорого.";
        }
        if (base.deviationPercent().signum() > 0 && month.positionPercent() > 66) {
            return "Итог: курс " + relation(base.deviationPercent()) + " за " + base.days()
                    + " дн. и " + month.zone() + " за " + month.days() + " дн. — по статистике периода "
                    + code + " сейчас стоит относительно дорого. Можно дождаться снижения: /alert " + lower
                    + " ниже среднего";
        }
        return "Итог: курс близок к обычному уровню последних недель — " + relation(base.deviationPercent())
                + " за " + base.days() + " дн.";
    }

    /** Уведомление по кнопке: «advalert:USD:BELOW:14». */
    static String[] parseAlertPayload(String payload) {
        String[] p = payload.split(":");
        if (p.length != 3 || !p[2].matches("7|14|30") || !p[1].matches("BELOW|ABOVE")) {
            throw new UserInputException("Кнопка устарела — откройте /advice заново.");
        }
        return p;
    }
}
