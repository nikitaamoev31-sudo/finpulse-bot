package ru.amoev.finpulse.rates;

import java.math.BigDecimal;
import java.math.MathContext;
import java.time.LocalDate;

/**
 * Курс одной единицы валюты в рублях.
 *
 * @param previousRubPerUnit курс на прошлую дату (для фиата) или 24 часа назад (для крипты), может быть null
 */
public record Quote(
        String code,
        String name,
        BigDecimal rubPerUnit,
        BigDecimal previousRubPerUnit,
        LocalDate date,
        String source) {

    public static Quote rub() {
        return new Quote("RUB", "Российский рубль", BigDecimal.ONE, BigDecimal.ONE, LocalDate.now(), "—");
    }

    /** Изменение в процентах к прошлому значению или null, если сравнивать не с чем. */
    public BigDecimal changePercent() {
        if (previousRubPerUnit == null || previousRubPerUnit.signum() == 0) {
            return null;
        }
        return rubPerUnit.subtract(previousRubPerUnit)
                .divide(previousRubPerUnit, MathContext.DECIMAL64)
                .multiply(BigDecimal.valueOf(100));
    }
}
