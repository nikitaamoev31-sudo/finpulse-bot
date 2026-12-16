package ru.amoev.finpulse.command;

import java.math.BigDecimal;
import java.util.Map;
import ru.amoev.finpulse.common.Formats;

/** Общие кусочки оформления ответов. */
final class Messages {

    private static final Map<String, String> FLAGS = Map.ofEntries(
            Map.entry("USD", "🇺🇸"), Map.entry("EUR", "🇪🇺"), Map.entry("CNY", "🇨🇳"),
            Map.entry("GEL", "🇬🇪"), Map.entry("KZT", "🇰🇿"), Map.entry("TRY", "🇹🇷"),
            Map.entry("GBP", "🇬🇧"), Map.entry("JPY", "🇯🇵"), Map.entry("AMD", "🇦🇲"),
            Map.entry("AED", "🇦🇪"), Map.entry("BYN", "🇧🇾"), Map.entry("CHF", "🇨🇭"),
            Map.entry("UZS", "🇺🇿"), Map.entry("RUB", "🇷🇺"), Map.entry("BTC", "₿"),
            Map.entry("ETH", "◆"), Map.entry("TON", "💎"), Map.entry("USDT", "💵"),
            Map.entry("SOL", "☀️"));

    private Messages() {}

    static String flag(String code) {
        return FLAGS.getOrDefault(code, "💱");
    }

    /** «▲ +0,45%» / «▼ −1,20%» / «» */
    static String change(BigDecimal percent) {
        if (percent == null) {
            return "";
        }
        String arrow = percent.signum() > 0 ? "▲" : percent.signum() < 0 ? "▼" : "•";
        return arrow + " " + Formats.percent(percent);
    }
}
