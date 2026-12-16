package ru.amoev.finpulse.rates.cbr;

import java.time.LocalDate;
import java.util.Map;
import java.util.Optional;

/** Курсы ЦБ на дату установления. */
public record CbrDaily(LocalDate date, Map<String, CbrValute> valutes) {

    public Optional<CbrValute> find(String code) {
        return Optional.ofNullable(valutes.get(code));
    }
}
