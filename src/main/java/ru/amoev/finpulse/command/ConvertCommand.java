package ru.amoev.finpulse.command;

import java.math.BigDecimal;
import java.math.MathContext;
import java.util.List;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import ru.amoev.finpulse.common.Formats;
import ru.amoev.finpulse.common.UserInputException;
import ru.amoev.finpulse.rates.Conversion;
import ru.amoev.finpulse.rates.Quote;
import ru.amoev.finpulse.rates.RateService;
import ru.amoev.finpulse.settings.SettingsService;

@Component
@Order(2)
public class ConvertCommand implements Command {

    /** «100 usd gel», «100 долларов в лари», «0,5 btc», «1 000 ₽ в $» */
    private static final Pattern PATTERN = Pattern.compile(
            "^\\s*(\\d[\\d\\s _]*(?:[.,]\\d+)?)\\s*([\\p{L}$€₽¥₾£₸]+)"
                    + "(?:\\s*(?:в|во|to|in|->|=|на)?\\s*([\\p{L}$€₽¥₾£₸]+))?\\s*\\??\\s*$",
            Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);

    public record Request(BigDecimal amount, String from, String to) {}

    private final RateService rates;
    private final SettingsService settings;

    public ConvertCommand(RateService rates, SettingsService settings) {
        this.rates = rates;
        this.settings = settings;
    }

    @Override
    public String name() {
        return "convert";
    }

    @Override
    public List<String> aliases() {
        return List.of("конвертер", "перевести");
    }

    @Override
    public String description() {
        return "конвертер между любыми валютами";
    }

    @Override
    public String example() {
        return "/convert 100 usd gel";
    }

    /** Пытается распознать конвертацию в свободном тексте. */
    public Optional<Request> tryParse(String text) {
        Matcher m = PATTERN.matcher(text);
        if (!m.matches()) {
            return Optional.empty();
        }
        Optional<String> from = rates.resolveOptional(m.group(2));
        if (from.isEmpty()) {
            return Optional.empty();
        }
        String to;
        if (m.group(3) != null) {
            Optional<String> resolved = rates.resolveOptional(m.group(3));
            if (resolved.isEmpty()) {
                return Optional.empty();
            }
            to = resolved.get();
        } else {
            to = "RUB".equals(from.get()) ? "USD" : "RUB";
        }
        return Optional.of(new Request(Formats.parseAmount(m.group(1)), from.get(), to));
    }

    @Override
    public BotResponse handle(long chatId, String args) {
        if (args.isBlank()) {
            throw new UserInputException("Напишите сумму и валюты, например: /convert 100 usd gel");
        }
        Request request = tryParse(args).orElseThrow(() -> new UserInputException(
                "Не понял запрос. Формат: /convert 100 usd gel или просто «100 долларов в лари»"));
        return convert(chatId, request);
    }

    public BotResponse convert(long chatId, Request request) {
        if (request.from().equals(request.to())) {
            throw new UserInputException("Валюты совпадают — выберите разные.");
        }
        Conversion c = rates.convert(request.amount(), request.from(), request.to());
        String text = "💱 <b>" + Formats.amount(c.amount()) + " " + c.from().code() + " = "
                + Formats.amount(c.result()) + " " + c.to().code() + "</b>\n\n"
                + "1 " + c.from().code() + " = " + Formats.number(c.rate()) + " " + c.to().code() + "\n"
                + "1 " + c.to().code() + " = " + Formats.number(BigDecimal.ONE.divide(c.rate(), MathContext.DECIMAL64))
                + " " + c.from().code() + "\n\n"
                + source(c.from(), c.to())
                + "\n\n" + spreadAndScenarios(c, settings.spread(chatId));
        return BotResponse.text(text);
    }

    /** С учётом спреда обменника и что будет при изменении курса на ±1% и ±3%. */
    static String spreadAndScenarios(Conversion c, BigDecimal spreadPercent) {
        String to = c.to().code();
        StringBuilder sb = new StringBuilder();
        BigDecimal received = c.result();
        if (spreadPercent.signum() > 0) {
            received = c.result().multiply(BigDecimal.ONE.subtract(spreadPercent.movePointLeft(2)));
            sb.append("🏦 С учётом спреда ").append(SpreadCommand.percent(spreadPercent)).append(": ≈ <b>")
                    .append(Formats.amount(received)).append(' ').append(to).append("</b> (−")
                    .append(Formats.amount(c.result().subtract(received))).append(' ').append(to).append(")\n");
        }
        sb.append("📐 Если курс изменится: ");
        int[] moves = {-3, -1, 1, 3};
        for (int i = 0; i < moves.length; i++) {
            BigDecimal value = received.multiply(BigDecimal.ONE.add(BigDecimal.valueOf(moves[i]).movePointLeft(2)));
            sb.append(moves[i] > 0 ? "+" : "−").append(Math.abs(moves[i])).append("% → ")
                    .append(Formats.amount(value));
            sb.append(i < moves.length - 1 ? " · " : " " + to);
        }
        if (spreadPercent.signum() == 0) {
            sb.append("\nУчесть комиссию обменника: <code>/spread 1,5</code>");
        }
        return sb.toString();
    }

    private static String source(Quote a, Quote b) {
        String sa = sourceOf(a);
        String sb = sourceOf(b);
        if (sa.isEmpty()) return sb;
        if (sb.isEmpty() || sa.equals(sb)) return sa;
        return sa + "; " + sb;
    }

    private static String sourceOf(Quote q) {
        return switch (q.source()) {
            case "ЦБ РФ" -> "Курс ЦБ РФ на " + q.date().format(Formats.DATE);
            case "CoinGecko" -> "Цена криптовалюты — CoinGecko";
            default -> "";
        };
    }
}
