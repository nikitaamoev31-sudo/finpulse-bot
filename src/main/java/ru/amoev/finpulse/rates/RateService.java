package ru.amoev.finpulse.rates;

import java.math.BigDecimal;
import java.math.MathContext;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.springframework.stereotype.Service;
import ru.amoev.finpulse.common.UserInputException;
import ru.amoev.finpulse.currency.CurrencyCatalog;
import ru.amoev.finpulse.currency.CurrencyKind;
import ru.amoev.finpulse.rates.cbr.CbrRateProvider;

/** Единая точка доступа к курсам: выбирает источник по валюте, считает кросс-курсы через рубль. */
@Service
public class RateService {

    private final List<RateProvider> providers;
    private final CurrencyCatalog catalog;
    private final CbrRateProvider cbr;

    public RateService(List<RateProvider> providers, CurrencyCatalog catalog, CbrRateProvider cbr) {
        this.providers = providers;
        this.catalog = catalog;
        this.cbr = cbr;
    }

    /** Понимает «usd», «доллар», «$». */
    public String resolve(String token) {
        return catalog.resolve(token).orElseThrow(() -> new UserInputException(
                "Не знаю валюту «" + token + "». Список валют — /currencies"));
    }

    public Optional<String> resolveOptional(String token) {
        return catalog.resolve(token);
    }

    public Quote quote(String code) {
        if (catalog.kindOf(code) == CurrencyKind.RUB) {
            return Quote.rub();
        }
        return provider(code).quote(code);
    }

    public Conversion convert(BigDecimal amount, String fromCode, String toCode) {
        if (amount.signum() <= 0) {
            throw new UserInputException("Сумма должна быть больше нуля.");
        }
        Quote from = quote(fromCode);
        Quote to = quote(toCode);
        BigDecimal rate = from.rubPerUnit().divide(to.rubPerUnit(), MathContext.DECIMAL64);
        return new Conversion(amount, from, to, amount.multiply(rate, MathContext.DECIMAL64), rate);
    }

    public List<RatePoint> history(String code, int days) {
        if (catalog.kindOf(code) == CurrencyKind.RUB) {
            throw new UserInputException("Курс рубля к рублю всегда 1 — выберите другую валюту, например /chart usd");
        }
        List<RatePoint> points = provider(code).history(code, days);
        if (points.size() < 2) {
            throw new UserInputException("Мало данных для графика " + code + " за " + days + " дн.");
        }
        return points;
    }

    public Set<String> fiatCodes() {
        return cbr.availableCodes();
    }

    public Set<String> cryptoCodes() {
        return catalog.cryptoCodes();
    }

    private RateProvider provider(String code) {
        return providers.stream()
                .filter(p -> p.supports(code))
                .findFirst()
                .orElseThrow(() -> new UserInputException("Нет источника курса для «" + code + "»"));
    }
}
