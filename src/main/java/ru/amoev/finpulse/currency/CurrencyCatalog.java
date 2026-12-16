package ru.amoev.finpulse.currency;

import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import org.springframework.stereotype.Component;

/**
 * Понимает, как пользователи называют валюты: «usd», «$», «доллар», «долларов», «биткоин».
 * Неизвестный трёхбуквенный код считается фиатной валютой — его проверит источник ЦБ.
 */
@Component
public class CurrencyCatalog {

    /** Криптовалюты: код → id в CoinGecko. */
    private static final Map<String, String> CRYPTO_IDS = Map.of(
            "BTC", "bitcoin",
            "ETH", "ethereum",
            "TON", "the-open-network",
            "USDT", "tether",
            "SOL", "solana");

    private static final Map<String, String> CRYPTO_NAMES = Map.of(
            "BTC", "Bitcoin",
            "ETH", "Ethereum",
            "TON", "Toncoin",
            "USDT", "Tether",
            "SOL", "Solana");

    /** Основы слов: «доллар» покрывает «доллары», «долларов», «доллара». */
    private static final Map<String, String> STEMS = new LinkedHashMap<>();

    static {
        STEMS.put("рубл", "RUB");
        STEMS.put("руб", "RUB");
        STEMS.put("долл", "USD");
        STEMS.put("бакс", "USD");
        STEMS.put("евро", "EUR");
        STEMS.put("юан", "CNY");
        STEMS.put("лари", "GEL");
        STEMS.put("тенге", "KZT");
        STEMS.put("лир", "TRY");
        STEMS.put("фунт", "GBP");
        STEMS.put("иен", "JPY");
        STEMS.put("йен", "JPY");
        STEMS.put("драм", "AMD");
        STEMS.put("дирхам", "AED");
        STEMS.put("франк", "CHF");
        STEMS.put("сум", "UZS");
        STEMS.put("биткоин", "BTC");
        STEMS.put("биток", "BTC");
        STEMS.put("эфир", "ETH");
        STEMS.put("тон", "TON");
        STEMS.put("тезер", "USDT");
        STEMS.put("солан", "SOL");
    }

    private static final Map<String, String> SYMBOLS = Map.of(
            "$", "USD", "€", "EUR", "₽", "RUB", "¥", "CNY", "₾", "GEL", "£", "GBP", "₸", "KZT");

    public Optional<String> resolve(String token) {
        if (token == null || token.isBlank()) {
            return Optional.empty();
        }
        String raw = token.trim();
        if (SYMBOLS.containsKey(raw)) {
            return Optional.of(SYMBOLS.get(raw));
        }
        String lower = raw.toLowerCase(Locale.ROOT).replace('ё', 'е');
        for (Map.Entry<String, String> stem : STEMS.entrySet()) {
            if (lower.startsWith(stem.getKey())) {
                return Optional.of(stem.getValue());
            }
        }
        String upper = raw.toUpperCase(Locale.ROOT);
        if (CRYPTO_IDS.containsKey(upper) || upper.matches("[A-Z]{3}")) {
            return Optional.of(upper);
        }
        return Optional.empty();
    }

    public CurrencyKind kindOf(String code) {
        if ("RUB".equals(code)) {
            return CurrencyKind.RUB;
        }
        return CRYPTO_IDS.containsKey(code) ? CurrencyKind.CRYPTO : CurrencyKind.FIAT;
    }

    public Optional<String> coinGeckoId(String code) {
        return Optional.ofNullable(CRYPTO_IDS.get(code));
    }

    public String cryptoName(String code) {
        return CRYPTO_NAMES.getOrDefault(code, code);
    }

    public Set<String> cryptoCodes() {
        return new TreeSet<>(CRYPTO_IDS.keySet());
    }
}
