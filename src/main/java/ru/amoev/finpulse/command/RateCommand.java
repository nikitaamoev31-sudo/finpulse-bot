package ru.amoev.finpulse.command;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import ru.amoev.finpulse.common.ApiUnavailableException;
import ru.amoev.finpulse.common.Formats;
import ru.amoev.finpulse.common.UserInputException;
import ru.amoev.finpulse.config.FinPulseProperties;
import ru.amoev.finpulse.rates.Quote;
import ru.amoev.finpulse.rates.RateService;

@Component
@Order(1)
public class RateCommand implements Command {

    private static final int MAX_CODES = 10;

    private final RateService rates;
    private final List<String> defaultCodes;

    public RateCommand(RateService rates, FinPulseProperties properties) {
        this.rates = rates;
        this.defaultCodes = properties.rates().defaultCodes();
    }

    @Override
    public String name() {
        return "rate";
    }

    @Override
    public List<String> aliases() {
        return List.of("курс", "курсы", "rates");
    }

    @Override
    public String description() {
        return "курсы валют и криптовалют к рублю";
    }

    @Override
    public String example() {
        return "/rate usd eur btc";
    }

    @Override
    public BotResponse handle(long chatId, String args) {
        Set<String> codes = new LinkedHashSet<>();
        if (args.isBlank()) {
            codes.addAll(defaultCodes);
        } else {
            Arrays.stream(args.split("[\\s,]+")).filter(t -> !t.isBlank()).map(rates::resolve).forEach(codes::add);
        }
        codes.remove("RUB");
        if (codes.isEmpty()) {
            throw new UserInputException("Рубль к рублю — всегда 1 😉 Укажите другую валюту: /rate usd");
        }
        if (codes.size() > MAX_CODES) {
            throw new UserInputException("За раз покажу не больше " + MAX_CODES + " валют.");
        }

        List<String> lines = new ArrayList<>();
        LocalDate cbrDate = null;
        boolean crypto = false;
        int failed = 0;
        for (String code : codes) {
            try {
                Quote q = rates.quote(code);
                lines.add(Messages.flag(code) + " <b>" + code + "</b> " + Formats.number(q.rubPerUnit()) + " ₽  "
                        + Messages.change(q.changePercent()));
                if ("ЦБ РФ".equals(q.source())) {
                    cbrDate = q.date();
                } else {
                    crypto = true;
                }
            } catch (ApiUnavailableException e) {
                failed++;
                lines.add(Messages.flag(code) + " <b>" + code + "</b> — источник недоступен");
            }
        }
        if (failed == codes.size()) {
            throw new ApiUnavailableException("Все источники курсов недоступны");
        }

        StringBuilder sb = new StringBuilder("💱 <b>Курсы к рублю</b>\n\n");
        lines.forEach(l -> sb.append(l).append('\n'));
        sb.append('\n');
        if (cbrDate != null) {
            sb.append("ЦБ РФ на ").append(cbrDate.format(Formats.DATE)).append(", изменение к прошлой дате\n");
        }
        if (crypto) {
            sb.append("Криптовалюты — CoinGecko, изменение за 24 ч\n");
        }

        String first = codes.iterator().next();
        return BotResponse.text(sb.toString().trim()).withButtons(List.of(
                List.of(new BotResponse.Button("📊 Разбор " + first, "advice:" + first),
                        new BotResponse.Button("📈 График " + first, "chart:" + first + ":30")),
                List.of(new BotResponse.Button("🔔 Уведомление", "alerthint:" + first))));
    }
}
