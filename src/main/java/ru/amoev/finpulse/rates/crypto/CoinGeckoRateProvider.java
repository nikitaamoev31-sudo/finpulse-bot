package ru.amoev.finpulse.rates.crypto;

import java.math.BigDecimal;
import java.math.MathContext;
import java.time.LocalDate;
import java.util.List;
import org.springframework.stereotype.Component;
import ru.amoev.finpulse.currency.CurrencyCatalog;
import ru.amoev.finpulse.currency.CurrencyKind;
import ru.amoev.finpulse.rates.Quote;
import ru.amoev.finpulse.rates.RatePoint;
import ru.amoev.finpulse.rates.RateProvider;

/** Цены криптовалют в рублях от CoinGecko. */
@Component
public class CoinGeckoRateProvider implements RateProvider {

    private final CoinGeckoClient client;
    private final CurrencyCatalog catalog;

    public CoinGeckoRateProvider(CoinGeckoClient client, CurrencyCatalog catalog) {
        this.client = client;
        this.catalog = catalog;
    }

    @Override
    public boolean supports(String code) {
        return catalog.kindOf(code) == CurrencyKind.CRYPTO;
    }

    @Override
    public Quote quote(String code) {
        String id = catalog.coinGeckoId(code).orElseThrow();
        CoinGeckoClient.CoinPrice price = client.price(id);
        BigDecimal previous = null;
        if (price.change24hPercent() != null) {
            BigDecimal factor = BigDecimal.ONE.add(price.change24hPercent().divide(BigDecimal.valueOf(100), MathContext.DECIMAL64));
            if (factor.signum() > 0) {
                previous = price.rub().divide(factor, MathContext.DECIMAL64);
            }
        }
        return new Quote(code, catalog.cryptoName(code), price.rub(), previous, LocalDate.now(), "CoinGecko");
    }

    @Override
    public List<RatePoint> history(String code, int days) {
        return client.history(catalog.coinGeckoId(code).orElseThrow(), days);
    }
}
