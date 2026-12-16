package ru.amoev.finpulse.chart;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;
import ru.amoev.finpulse.rates.RatePoint;

class ChartStatsAndRendererTest {

    private final List<RatePoint> points = List.of(
            new RatePoint(LocalDate.of(2026, 12, 1), new BigDecimal("90")),
            new RatePoint(LocalDate.of(2026, 12, 2), new BigDecimal("88")),
            new RatePoint(LocalDate.of(2026, 12, 3), new BigDecimal("99")));

    @Test
    void calculatesStats() {
        ChartStats s = ChartStats.of(points);
        assertThat(s.min().rubPerUnit()).isEqualByComparingTo("88");
        assertThat(s.max().date()).isEqualTo(LocalDate.of(2026, 12, 3));
        assertThat(s.average()).isEqualByComparingTo("92.33333333");
        assertThat(s.changePercent()).isEqualByComparingTo("10");
    }

    @Test
    void rendersPng() {
        byte[] png = new ChartRenderer().render("USD", points, 30);
        assertThat(png.length).isGreaterThan(1000);
        assertThat(png[1]).isEqualTo((byte) 'P');
        assertThat(png[2]).isEqualTo((byte) 'N');
        assertThat(png[3]).isEqualTo((byte) 'G');
    }
}
