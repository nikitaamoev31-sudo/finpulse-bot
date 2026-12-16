package ru.amoev.finpulse.chart;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.time.ZoneOffset;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import org.knowm.xchart.BitmapEncoder;
import org.knowm.xchart.XYChart;
import org.knowm.xchart.XYChartBuilder;
import org.knowm.xchart.XYSeries;
import org.knowm.xchart.style.markers.SeriesMarkers;
import org.springframework.stereotype.Component;
import ru.amoev.finpulse.rates.RatePoint;

/** Рисует PNG-график курса для отправки фотографией в Telegram. */
@Component
public class ChartRenderer {

    private static final Color BACKGROUND = new Color(0x0F, 0x17, 0x2A);
    private static final Color GRID = new Color(0x1E, 0x29, 0x3B);
    private static final Color TEXT = new Color(0xCB, 0xD5, 0xE1);
    private static final Color UP = new Color(0x22, 0xC5, 0x5E);
    private static final Color DOWN = new Color(0xEF, 0x44, 0x44);

    public byte[] render(String code, List<RatePoint> points, int days) {
        ChartStats stats = ChartStats.of(points);
        Color line = stats.changePercent().signum() >= 0 ? UP : DOWN;

        XYChart chart = new XYChartBuilder()
                .width(960)
                .height(540)
                .title(code + "/RUB — " + days + " дн.")
                .build();

        var styler = chart.getStyler();
        styler.setLocale(Locale.forLanguageTag("ru-RU"));
        styler.setLegendVisible(false);
        styler.setChartBackgroundColor(BACKGROUND);
        styler.setPlotBackgroundColor(BACKGROUND);
        styler.setPlotBorderVisible(false);
        styler.setPlotGridLinesColor(GRID);
        styler.setPlotGridLinesStroke(new BasicStroke(1f));
        styler.setChartFontColor(TEXT);
        styler.setAxisTickLabelsColor(TEXT);
        styler.setChartTitleFont(new Font(Font.SANS_SERIF, Font.BOLD, 22));
        styler.setAxisTickLabelsFont(new Font(Font.SANS_SERIF, Font.PLAIN, 14));
        styler.setChartTitleBoxVisible(false);
        styler.setAxisTicksLineVisible(false);
        styler.setDatePattern(days > 120 ? "MM.yyyy" : "dd.MM");
        styler.setDecimalPattern(stats.max().rubPerUnit().doubleValue() >= 1000 ? "#,##0" : "#,##0.00");

        List<Date> x = points.stream()
                .map(p -> Date.from(p.date().atStartOfDay().toInstant(ZoneOffset.UTC)))
                .toList();
        List<Double> y = points.stream().map(p -> p.rubPerUnit().doubleValue()).toList();

        XYSeries series = chart.addSeries(code, x, y);
        series.setLineColor(line);
        series.setLineWidth(3f);
        series.setMarker(SeriesMarkers.NONE);

        try {
            return BitmapEncoder.getBitmapBytes(chart, BitmapEncoder.BitmapFormat.PNG);
        } catch (IOException e) {
            throw new UncheckedIOException("Не удалось нарисовать график", e);
        }
    }
}
