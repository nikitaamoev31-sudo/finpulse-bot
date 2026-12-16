package ru.amoev.finpulse.rates;

import java.util.List;

/**
 * Источник курсов. Бот работает только через этот контракт,
 * поэтому ЦБ или CoinGecko можно заменить другим API, не трогая команды.
 */
public interface RateProvider {

    boolean supports(String code);

    Quote quote(String code);

    /** Курс за последние {@code days} дней, по возрастанию даты. */
    List<RatePoint> history(String code, int days);
}
