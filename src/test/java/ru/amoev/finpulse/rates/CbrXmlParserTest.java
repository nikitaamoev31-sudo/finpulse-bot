package ru.amoev.finpulse.rates;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;
import ru.amoev.finpulse.FakeHttpFetcher;
import ru.amoev.finpulse.common.ApiUnavailableException;
import ru.amoev.finpulse.rates.cbr.CbrDaily;
import ru.amoev.finpulse.rates.cbr.CbrXmlParser;

class CbrXmlParserTest {

    @Test
    void parsesDailyRatesInWindows1251() {
        CbrDaily daily = CbrXmlParser.parseDaily(FakeHttpFetcher.fixture("cbr-daily-latest.xml"));
        assertThat(daily.date()).isEqualTo(LocalDate.of(2026, 12, 17));
        assertThat(daily.find("USD")).hasValueSatisfying(v -> {
            assertThat(v.id()).isEqualTo("R01235");
            assertThat(v.name()).isEqualTo("Доллар США");
            assertThat(v.rubPerUnit()).isEqualByComparingTo("92.5051");
        });
    }

    @Test
    void dividesByNominalWhenUnitRateMissing() {
        CbrDaily daily = CbrXmlParser.parseDaily(FakeHttpFetcher.fixture("cbr-daily-latest.xml"));
        assertThat(daily.find("AMD").orElseThrow().rubPerUnit()).isEqualByComparingTo("0.235");
    }

    @Test
    void parsesDynamics() {
        List<RatePoint> points = CbrXmlParser.parseDynamic(FakeHttpFetcher.fixture("cbr-dynamic-usd.xml"));
        assertThat(points).hasSize(5);
        assertThat(points.get(0).date()).isEqualTo(LocalDate.of(2026, 12, 10));
        assertThat(points.get(4).rubPerUnit()).isEqualByComparingTo("92.5051");
    }

    @Test
    void rejectsXxe() {
        String evil = """
                <?xml version="1.0"?>
                <!DOCTYPE ValCurs [<!ENTITY xxe SYSTEM "file:///etc/passwd">]>
                <ValCurs Date="17.12.2026"><Valute ID="R1"><CharCode>USD</CharCode><Name>&xxe;</Name>
                <Nominal>1</Nominal><Value>1</Value></Valute></ValCurs>""";
        assertThatThrownBy(() -> CbrXmlParser.parseDaily(evil.getBytes(StandardCharsets.UTF_8)))
                .isInstanceOf(ApiUnavailableException.class);
    }

    @Test
    void rejectsBrokenXml() {
        assertThatThrownBy(() -> CbrXmlParser.parseDaily("<html>503</html>".getBytes(StandardCharsets.UTF_8)))
                .isInstanceOf(ApiUnavailableException.class);
    }
}
