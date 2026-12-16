package ru.amoev.finpulse.common;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import org.junit.jupiter.api.Test;

class FormatsTest {

    @Test
    void formatsNumbersInRussianStyle() {
        assertThat(Formats.number(new BigDecimal("92.50513"))).isEqualTo("92,5051");
        assertThat(Formats.number(new BigDecimal("9000000"))).isEqualTo("9 000 000,00");
        assertThat(Formats.number(new BigDecimal("0.00001234567"))).isEqualTo("0,00001235");
        assertThat(Formats.number(new BigDecimal("0.5"))).isEqualTo("0,50");
        assertThat(Formats.amount(new BigDecimal("271.27595"))).isEqualTo("271,28");
        assertThat(Formats.percent(new BigDecimal("0.549"))).isEqualTo("+0,55%");
        assertThat(Formats.percent(new BigDecimal("-1.2"))).isEqualTo("-1,20%");
    }

    @Test
    void parsesAmountsWithSpacesAndCommas() {
        assertThat(Formats.parseAmount("1 000,5")).isEqualByComparingTo("1000.5");
        assertThat(Formats.parseAmount("100")).isEqualByComparingTo("100");
        assertThat(Formats.parseAmount("0.25")).isEqualByComparingTo("0.25");
        assertThatThrownBy(() -> Formats.parseAmount("1,2,3")).isInstanceOf(UserInputException.class);
        assertThatThrownBy(() -> Formats.parseAmount("12345678901234567")).isInstanceOf(UserInputException.class);
    }

    @Test
    void escapesHtml() {
        assertThat(Formats.html("<b>a & b</b>")).isEqualTo("&lt;b&gt;a &amp; b&lt;/b&gt;");
    }
}
