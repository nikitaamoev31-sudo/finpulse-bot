package ru.amoev.finpulse.rates.cbr;

import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import org.springframework.stereotype.Component;
import ru.amoev.finpulse.common.UserInputException;
import ru.amoev.finpulse.currency.CurrencyCatalog;
import ru.amoev.finpulse.currency.CurrencyKind;
import ru.amoev.finpulse.rates.Quote;
import ru.amoev.finpulse.rates.RatePoint;
import ru.amoev.finpulse.rates.RateProvider;

/** Официальные курсы ЦБ РФ для фиатных валют. */
@Component
public class CbrRateProvider implements RateProvider {

    private final CbrClient client;
    private final CurrencyCatalog catalog;

    public CbrRateProvider(CbrClient client, CurrencyCatalog catalog) {
        this.client = client;
        this.catalog = catalog;
    }

    @Override
    public boolean supports(String code) {
        return catalog.kindOf(code) == CurrencyKind.FIAT;
    }

    @Override
    public Quote quote(String code) {
        CbrDaily latest = client.latest();
        CbrValute valute = latest.find(code).orElseThrow(() -> unknown(code));
        CbrDaily previousDay = client.onDate(latest.date().minusDays(1));
        var previous = previousDay.find(code).map(CbrValute::rubPerUnit).orElse(null);
        return new Quote(code, valute.name(), valute.rubPerUnit(), previous, latest.date(), "ЦБ РФ");
    }

    @Override
    public List<RatePoint> history(String code, int days) {
        CbrDaily latest = client.latest();
        CbrValute valute = latest.find(code).orElseThrow(() -> unknown(code));
        return client.dynamic(valute.id(), latest.date().minusDays(days), latest.date());
    }

    public Set<String> availableCodes() {
        return new TreeSet<>(client.latest().valutes().keySet());
    }

    private static UserInputException unknown(String code) {
        return new UserInputException("ЦБ РФ не публикует курс «" + code + "». Список валют — /currencies");
    }
}
