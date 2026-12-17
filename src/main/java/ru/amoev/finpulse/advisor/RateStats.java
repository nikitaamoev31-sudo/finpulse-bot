package ru.amoev.finpulse.advisor;

import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;
import java.util.List;
import ru.amoev.finpulse.rates.RatePoint;

/**
 * Статистика курса за период.
 *
 * @param deviationPercent на сколько процентов текущий курс выше (+) или ниже (−) среднего
 * @param positionPercent  где текущий курс внутри диапазона: 0 — на минимуме, 100 — на максимуме
 */
public record RateStats(
        int days,
        BigDecimal current,
        BigDecimal average,
        BigDecimal min,
        BigDecimal max,
        BigDecimal deviationPercent,
        int positionPercent,
        int points) {

    public static RateStats of(int days, BigDecimal current, List<RatePoint> points) {
        List<BigDecimal> values = points.stream().map(RatePoint::rubPerUnit).toList();
        BigDecimal min = values.stream().reduce(current, BigDecimal::min);
        BigDecimal max = values.stream().reduce(current, BigDecimal::max);
        BigDecimal average = values.stream().reduce(BigDecimal.ZERO, BigDecimal::add)
                .divide(BigDecimal.valueOf(values.size()), 8, RoundingMode.HALF_UP);
        BigDecimal deviation = current.subtract(average)
                .divide(average, MathContext.DECIMAL64)
                .multiply(BigDecimal.valueOf(100));
        BigDecimal range = max.subtract(min);
        int position = range.signum() == 0
                ? 50
                : current.subtract(min).multiply(BigDecimal.valueOf(100))
                        .divide(range, 0, RoundingMode.HALF_UP).intValue();
        return new RateStats(days, current, average, min, max, deviation, position, values.size());
    }

    /** «нижняя треть диапазона», «у максимума периода» … */
    public String zone() {
        if (positionPercent <= 5) return "у минимума периода";
        if (positionPercent >= 95) return "у максимума периода";
        if (positionPercent < 34) return "в нижней трети диапазона";
        if (positionPercent > 66) return "в верхней трети диапазона";
        return "в середине диапазона";
    }
}
