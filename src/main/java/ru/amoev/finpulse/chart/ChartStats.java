package ru.amoev.finpulse.chart;

import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import ru.amoev.finpulse.rates.RatePoint;

/** Сводка по ряду курсов: начало, конец, минимум, максимум, среднее, изменение. */
public record ChartStats(
        RatePoint first,
        RatePoint last,
        RatePoint min,
        RatePoint max,
        BigDecimal average,
        BigDecimal changePercent) {

    public static ChartStats of(List<RatePoint> points) {
        if (points.isEmpty()) {
            throw new IllegalArgumentException("points is empty");
        }
        RatePoint first = points.get(0);
        RatePoint last = points.get(points.size() - 1);
        Comparator<RatePoint> byValue = Comparator.comparing(RatePoint::rubPerUnit);
        RatePoint min = points.stream().min(byValue).orElseThrow();
        RatePoint max = points.stream().max(byValue).orElseThrow();
        BigDecimal sum = points.stream().map(RatePoint::rubPerUnit).reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal average = sum.divide(BigDecimal.valueOf(points.size()), 8, RoundingMode.HALF_UP);
        BigDecimal change = first.rubPerUnit().signum() == 0
                ? BigDecimal.ZERO
                : last.rubPerUnit().subtract(first.rubPerUnit())
                        .divide(first.rubPerUnit(), MathContext.DECIMAL64)
                        .multiply(BigDecimal.valueOf(100));
        return new ChartStats(first, last, min, max, average, change);
    }

    public LocalDate from() {
        return first.date();
    }

    public LocalDate to() {
        return last.date();
    }
}
