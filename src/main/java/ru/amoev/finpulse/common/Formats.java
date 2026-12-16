package ru.amoev.finpulse.common;

import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/** Форматирование чисел и дат по-русски: «1 234,56», «17.12.2026». */
public final class Formats {

    public static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd.MM.yyyy");

    private static final DecimalFormatSymbols SYMBOLS;

    static {
        SYMBOLS = DecimalFormatSymbols.getInstance(Locale.forLanguageTag("ru-RU"));
        SYMBOLS.setGroupingSeparator(' ');
        SYMBOLS.setDecimalSeparator(',');
    }

    private Formats() {}

    /** Курс с разумной точностью: от 1000 — 2 знака, от 1 — до 4, меньше 1 — 4 значащие цифры. */
    public static String number(BigDecimal value) {
        BigDecimal abs = value.abs();
        int maxScale;
        if (abs.compareTo(BigDecimal.valueOf(1000)) >= 0) {
            maxScale = 2;
        } else if (abs.compareTo(BigDecimal.ONE) >= 0) {
            maxScale = 4;
        } else if (abs.signum() == 0) {
            maxScale = 2;
        } else {
            maxScale = Math.max(2, value.round(new MathContext(4)).scale());
        }
        DecimalFormat format = new DecimalFormat("#,##0." + "#".repeat(maxScale), SYMBOLS);
        format.setMinimumFractionDigits(2);
        format.setRoundingMode(RoundingMode.HALF_UP);
        return format.format(value);
    }

    /** Денежная сумма: 2 знака, для дробных меньше единицы — до 6 (0,000123 BTC). */
    public static String amount(BigDecimal value) {
        if (value.abs().compareTo(BigDecimal.ONE) < 0) {
            return number(value);
        }
        DecimalFormat format = new DecimalFormat("#,##0.00", SYMBOLS);
        format.setRoundingMode(RoundingMode.HALF_UP);
        return format.format(value);
    }

    public static String percent(BigDecimal value) {
        DecimalFormat format = new DecimalFormat("+0.00;-0.00", SYMBOLS);
        return format.format(value) + "%";
    }

    /** Экранирование для parse_mode=HTML в Telegram. */
    public static String html(String text) {
        return text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }

    /** Разбор суммы: «1 000,5», «1000.5», «1_000». */
    public static BigDecimal parseAmount(String raw) {
        String cleaned = raw.replaceAll("[\\s_ ]", "").replace(',', '.');
        if (!cleaned.matches("\\d{1,15}(\\.\\d{1,8})?")) {
            throw new UserInputException("Не понял число «" + raw + "». Пример: 100 или 99,5");
        }
        return new BigDecimal(cleaned);
    }
}
