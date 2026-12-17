package ru.amoev.finpulse.command;

import java.math.BigDecimal;
import java.util.List;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import ru.amoev.finpulse.common.Formats;
import ru.amoev.finpulse.settings.SettingsService;

/** Спред/комиссия обменника, которые учитываются в конвертере. */
@Component
@Order(8)
public class SpreadCommand implements Command {

    private final SettingsService settings;

    public SpreadCommand(SettingsService settings) {
        this.settings = settings;
    }

    @Override
    public String name() {
        return "spread";
    }

    @Override
    public List<String> aliases() {
        return List.of("спред", "комиссия");
    }

    @Override
    public String description() {
        return "учитывать комиссию обменника в конвертере";
    }

    @Override
    public String example() {
        return "/spread 1,5";
    }

    @Override
    public BotResponse handle(long chatId, String args) {
        if (args.isBlank()) {
            BigDecimal current = settings.spread(chatId);
            return BotResponse.text(current.signum() == 0
                    ? "Спред не задан — конвертер считает по курсу ЦБ. Задать: <code>/spread 1,5</code> (в процентах)"
                    : "Текущий спред: <b>" + percent(current) + "</b>. Изменить: <code>/spread 2</code>, выключить: <code>/spread 0</code>");
        }
        BigDecimal value = Formats.parseAmount(args.trim().replace("%", ""));
        settings.setSpread(chatId, value);
        return BotResponse.text(value.signum() == 0
                ? "Спред выключен — конвертер считает по курсу ЦБ."
                : "✅ Спред <b>" + percent(value) + "</b> сохранён. Теперь конвертер показывает, сколько вы получите в обменнике.\n"
                        + "Попробуйте: <code>100 долларов в лари</code>");
    }

    static String percent(BigDecimal value) {
        return value.stripTrailingZeros().toPlainString().replace('.', ',') + "%";
    }
}
