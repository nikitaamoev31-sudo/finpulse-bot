package ru.amoev.finpulse.currency;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class CurrencyCatalogTest {

    private final CurrencyCatalog catalog = new CurrencyCatalog();

    @Test
    void understandsCodesSymbolsAndRussianWords() {
        assertThat(catalog.resolve("usd")).contains("USD");
        assertThat(catalog.resolve("$")).contains("USD");
        assertThat(catalog.resolve("долларов")).contains("USD");
        assertThat(catalog.resolve("Евро")).contains("EUR");
        assertThat(catalog.resolve("лари")).contains("GEL");
        assertThat(catalog.resolve("рубли")).contains("RUB");
        assertThat(catalog.resolve("₽")).contains("RUB");
        assertThat(catalog.resolve("биткоин")).contains("BTC");
        assertThat(catalog.resolve("usdt")).contains("USDT");
        assertThat(catalog.resolve("kzt")).contains("KZT");
    }

    @Test
    void rejectsGarbage() {
        assertThat(catalog.resolve("hello")).isEmpty();
        assertThat(catalog.resolve("")).isEmpty();
        assertThat(catalog.resolve("12")).isEmpty();
    }

    @Test
    void classifiesCurrencies() {
        assertThat(catalog.kindOf("RUB")).isEqualTo(CurrencyKind.RUB);
        assertThat(catalog.kindOf("BTC")).isEqualTo(CurrencyKind.CRYPTO);
        assertThat(catalog.kindOf("USD")).isEqualTo(CurrencyKind.FIAT);
        assertThat(catalog.coinGeckoId("TON")).contains("the-open-network");
    }
}
