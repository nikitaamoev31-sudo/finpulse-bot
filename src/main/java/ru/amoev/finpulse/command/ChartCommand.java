package ru.amoev.finpulse.command;

import java.util.List;
import java.util.Set;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import ru.amoev.finpulse.chart.ChartRenderer;
import ru.amoev.finpulse.chart.ChartStats;
import ru.amoev.finpulse.common.Formats;
import ru.amoev.finpulse.common.UserInputException;
import ru.amoev.finpulse.rates.RatePoint;
import ru.amoev.finpulse.rates.RateService;

@Component
@Order(3)
public class ChartCommand implements Command, CallbackHandler {

    private static final Set<Integer> PERIODS = Set.of(7, 30, 90, 365);

    private final RateService rates;
    private final ChartRenderer renderer;

    public ChartCommand(RateService rates, ChartRenderer renderer) {
        this.rates = rates;
        this.renderer = renderer;
    }

    @Override
    public String name() {
        return "chart";
    }

    @Override
    public List<String> aliases() {
        return List.of("график");
    }

    @Override
    public String description() {
        return "график курса за 7, 30, 90 или 365 дней";
    }

    @Override
    public String example() {
        return "/chart usd 90";
    }

    @Override
    public BotResponse handle(long chatId, String args) {
        String[] parts = args.isBlank() ? new String[0] : args.trim().split("\\s+");
        String code = parts.length > 0 ? rates.resolve(parts[0]) : "USD";
        int days = 30;
        if (parts.length > 1) {
            try {
                days = Integer.parseInt(parts[1]);
            } catch (NumberFormatException e) {
                days = -1;
            }
            if (!PERIODS.contains(days)) {
                throw new UserInputException("Период — 7, 30, 90 или 365 дней. Пример: /chart usd 90");
            }
        }
        return chart(code, days);
    }

    @Override
    public String callbackPrefix() {
        return "chart";
    }

    /** payload: «USD:30» */
    @Override
    public BotResponse handleCallback(long chatId, String payload) {
        String[] p = payload.split(":");
        if (p.length != 2 || !PERIODS.contains(parseOr(p[1]))) {
            throw new UserInputException("Кнопка устарела — запросите график заново: /chart");
        }
        return chart(rates.resolve(p[0]), Integer.parseInt(p[1]));
    }

    private BotResponse chart(String code, int days) {
        List<RatePoint> points = rates.history(code, days);
        ChartStats s = ChartStats.of(points);
        byte[] png = renderer.render(code, points, days);
        String caption = "📈 <b>" + code + "/RUB</b> за " + days + " дн. "
                + "(" + s.from().format(Formats.DATE) + " — " + s.to().format(Formats.DATE) + ")\n\n"
                + "Сейчас: <b>" + Formats.number(s.last().rubPerUnit()) + " ₽</b>  " + Messages.change(s.changePercent()) + "\n"
                + "Мин: " + Formats.number(s.min().rubPerUnit()) + " ₽ (" + s.min().date().format(Formats.DATE) + ")\n"
                + "Макс: " + Formats.number(s.max().rubPerUnit()) + " ₽ (" + s.max().date().format(Formats.DATE) + ")\n"
                + "Среднее: " + Formats.number(s.average()) + " ₽";
        List<BotResponse.Button> row = PERIODS.stream().sorted()
                .map(d -> new BotResponse.Button((d == days ? "• " : "") + (d == 365 ? "1 год" : d + " дн."),
                        "chart:" + code + ":" + d))
                .toList();
        return BotResponse.photo(png, caption, List.of(row));
    }

    private static int parseOr(String s) {
        try {
            return Integer.parseInt(s);
        } catch (NumberFormatException e) {
            return -1;
        }
    }
}
