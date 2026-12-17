package ru.amoev.finpulse;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.cache.CacheManager;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import ru.amoev.finpulse.advisor.RateSnapshotRepository;
import ru.amoev.finpulse.advisor.SnapshotRecorder;
import ru.amoev.finpulse.alert.AlertService;
import ru.amoev.finpulse.settings.UserSettingsRepository;
import ru.amoev.finpulse.alert.PriceAlertRepository;
import ru.amoev.finpulse.command.BotResponse;
import ru.amoev.finpulse.command.CommandRouter;
import ru.amoev.finpulse.history.RequestLogRepository;

/** Сценарии пользователя от текста сообщения до ответа: роутер, команды, кэш, БД, разбор внешних API. */
@SpringBootTest
@ActiveProfiles("test")
@Import(TestConfig.class)
class BotScenarioTest {

    private static final long ALICE = 1001;
    private static final long BOB = 2002;

    @Autowired CommandRouter router;
    @Autowired FakeHttpFetcher http;
    @Autowired CacheManager caches;
    @Autowired AlertService alertService;
    @Autowired PriceAlertRepository alerts;
    @Autowired RequestLogRepository logs;
    @Autowired SnapshotRecorder recorder;
    @Autowired RateSnapshotRepository snapshots;
    @Autowired UserSettingsRepository settings;

    @BeforeEach
    void reset() {
        caches.getCacheNames().forEach(n -> caches.getCache(n).clear());
        http.cbrDown = false;
        http.coinGeckoDown = false;
        http.mirrorDown = false;
        http.requests.clear();
        alerts.deleteAll();
        logs.deleteAll();
        snapshots.deleteAll();
        settings.deleteAll();
    }

    private String say(long chat, String text) {
        return router.handleText(chat, text).html();
    }

    @Test
    void startShowsMenuAndHelpListsCommands() {
        BotResponse start = router.handleText(ALICE, "/start");
        assertThat(start.mainMenu()).isTrue();
        assertThat(start.html()).contains("FinPulse");
        assertThat(say(ALICE, "/help")).contains("/rate", "/convert", "/chart", "/alert", "/alerts", "/history");
    }

    @Test
    void rateShowsCbrAndCryptoWithChange() {
        String reply = say(ALICE, "/rate usd eur btc");
        assertThat(reply).contains("USD</b> 92,5051 ₽", "▲ +0,55%");
        assertThat(reply).contains("EUR</b> 100,1234 ₽", "▼ -0,87%");
        assertThat(reply).contains("BTC</b> 9 000 000,00 ₽", "▲ +2,50%");
        assertThat(reply).contains("ЦБ РФ на 17.12.2026", "CoinGecko");
    }

    @Test
    void ratesAreCached() {
        say(ALICE, "/rate usd");
        int afterFirst = http.requests.size();
        say(ALICE, "/rate usd");
        assertThat(http.requests).hasSize(afterFirst);
    }

    @Test
    void currencyWordAloneShowsRate() {
        assertThat(say(ALICE, "доллар")).contains("USD</b> 92,5051");
        assertThat(say(ALICE, "курс евро")).contains("EUR</b> 100,1234");
    }

    @Test
    void freeTextConversionWithRussianWords() {
        assertThat(say(ALICE, "100 долларов в лари")).contains("100,00 USD = 271,28 GEL");
        assertThat(say(ALICE, "1 000 ₽")).contains("1 000,00 RUB = 10,81 USD");
        assertThat(say(ALICE, "/convert 0,5 btc usd")).contains("0,50 BTC = 48 645,97 USD", "1 USD = 0,00001028 BTC");
    }

    @Test
    void convertExplainsBadInput() {
        assertThat(say(ALICE, "/convert")).contains("Напишите сумму");
        assertThat(say(ALICE, "/convert 100 usd usd")).contains("совпадают");
        assertThat(say(ALICE, "/rate xyz")).contains("ЦБ РФ не публикует курс «XYZ»");
        assertThat(say(ALICE, "/rate <script>")).contains("&lt;script&gt;").doesNotContain("<script>");
    }

    @Test
    void chartReturnsPngWithStatsAndPeriodButtons() {
        BotResponse chart = router.handleText(ALICE, "/chart usd");
        assertThat(chart.hasImage()).isTrue();
        assertThat(chart.html()).contains("USD/RUB", "Мин: 89,50 ₽", "Макс: 92,5051 ₽", "▲ +2,78%");
        assertThat(chart.buttons().get(0)).extracting(BotResponse.Button::callbackData)
                .contains("chart:USD:7", "chart:USD:90");

        BotResponse viaButton = router.handleCallback(ALICE, "chart:BTC:7");
        assertThat(viaButton.hasImage()).isTrue();
        assertThat(viaButton.html()).contains("BTC/RUB</b> за 7 дн.");
        assertThat(say(ALICE, "/chart usd 13")).contains("Период");
    }

    @Test
    void alertLifecycle() {
        assertThat(say(ALICE, "/alert usd > 95")).contains("Уведомление создано", "USD ≥ 95,00 ₽");
        assertThat(say(ALICE, "/alert btc ниже 8 500 000")).contains("BTC ≤ 8 500 000,00 ₽");
        assertThat(say(ALICE, "/alert usd 95")).contains("Формат");

        BotResponse list = router.handleText(ALICE, "/alerts");
        assertThat(list.html()).contains("1. USD ≥ 95,00 ₽", "2. BTC ≤ 8 500 000,00 ₽");
        String deleteFirst = list.buttons().get(0).get(0).callbackData();

        // Чужое уведомление удалить нельзя
        assertThat(router.handleCallback(BOB, deleteFirst).html()).contains("не найдено");
        assertThat(say(BOB, "/alerts")).contains("Активных уведомлений нет");

        assertThat(router.handleCallback(ALICE, deleteFirst).html()).contains("Удалено: USD", "1. BTC");
    }

    @Test
    void alertTriggersOnceWhenThresholdCrossed() {
        say(ALICE, "/alert usd > 90");   // уже выполнено: 92,5
        say(ALICE, "/alert usd > 100");  // ещё нет
        List<AlertService.Triggered> first = alertService.checkAll();
        assertThat(first).hasSize(1);
        assertThat(first.get(0).alert().getThreshold()).isEqualByComparingTo("90");
        assertThat(alertService.checkAll()).isEmpty();
        assertThat(say(ALICE, "/alerts")).contains("USD ≥ 100,00").doesNotContain("90,00");
    }

    @Test
    void alertLimitPerUser() {
        for (int i = 0; i < 3; i++) say(ALICE, "/alert usd > " + (100 + i));
        assertThat(say(ALICE, "/alert usd > 200")).contains("не больше 3");
        assertThat(say(BOB, "/alert usd > 200")).contains("создано");
    }

    @Test
    void historyIsSeparatedPerUser() {
        say(ALICE, "/rate usd");
        say(ALICE, "100 usd в gel");
        say(BOB, "/chart btc");
        String alice = say(ALICE, "/history");
        assertThat(alice).contains("/rate usd", "/convert");
        assertThat(alice).doesNotContain("/chart");
        assertThat(say(2023, "/history")).contains("История пуста");
    }

    @Test
    void externalApiFailuresDoNotBreakBot() {
        http.cbrDown = true;
        http.mirrorDown = true;
        assertThat(say(ALICE, "/rate usd")).isEqualTo("😔 Источник курсов сейчас недоступен. Попробуйте через минуту.");
        assertThat(say(ALICE, "/rate usd btc")).contains("USD</b> — источник недоступен", "BTC</b> 9 000 000,00");
        http.cbrDown = false;
        http.mirrorDown = false;
        http.coinGeckoDown = true;
        assertThat(say(ALICE, "/chart btc")).contains("недоступен");
        assertThat(say(ALICE, "/history")).contains("❌");
    }

    @Test
    void fallsBackToCbrMirrorWhenCbrIsUnreachable() {
        http.cbrDown = true;
        assertThat(say(ALICE, "/rate usd kzt")).contains("USD</b> 83,7233 ₽", "▲ +0,44%", "KZT</b> 0,1791 ₽");
        assertThat(say(ALICE, "100 usd в gel")).contains("100,00 USD = 258,67 GEL");
        BotResponse chart = router.handleText(ALICE, "/chart usd 7");
        assertThat(chart.hasImage()).as(chart.html()).isTrue();
        assertThat(chart.html()).contains("Мин: 82,90 ₽ (15.12.2026)", "Сейчас: <b>83,7233 ₽");
        assertThat(say(ALICE, "/chart usd 365")).contains("максимум за 90 дней");
        assertThat(http.requests).anyMatch(u -> u.contains("cbr-mirror.test"));
    }

    @Test
    void adviceComparesCurrentRateWithPeriodStats() {
        BotResponse advice = router.handleText(ALICE, "/advice usd");
        assertThat(advice.html()).contains(
                "USD/RUB — разбор курса", "Сейчас: <b>92,5051 ₽</b> (ЦБ РФ, 17.12.2026)",
                "<b>7 дн.</b>: среднее 91,001 · мин 89,50 · макс 92,5051",
                "выше среднего на 1,65%, у максимума периода", "<b>30 дн.</b>",
                "относительно дорого", "не инвестиционная рекомендация");
        assertThat(advice.buttons().get(0).get(0).callbackData()).isEqualTo("advalert:USD:BELOW:14");
        assertThat(say(ALICE, "анализ евро")).contains("EUR/RUB — разбор курса");
        assertThat(say(ALICE, "/advice rub")).contains("Рубль к рублю");
    }

    @Test
    void alertsRelativeToAverage() {
        assertThat(say(ALICE, "/alert usd ниже среднего за 14 дней на 1%"))
                .contains("USD ≤ среднего за 14 дн. −1%", "среднее за 14 дн.: 91,001 ₽", "порог: 90,091 ₽")
                .doesNotContain("уже выполняется");
        assertThat(say(ALICE, "/alert usd выше среднего 7 на 1%")).contains("уже выполняется");
        assertThat(router.handleCallback(ALICE, "advalert:USD:BELOW:14").html()).contains("Уведомление создано");
        assertThat(say(ALICE, "/alerts")).contains("1. USD ≤ среднего за 14 дн. −1%", "2. USD ≥ среднего за 7 дн. +1%");

        List<AlertService.Triggered> triggered = alertService.checkAll();
        assertThat(triggered).hasSize(1);
        assertThat(triggered.get(0).average()).isEqualByComparingTo("91.00102");
        assertThat(triggered.get(0).target()).isEqualByComparingTo("91.9110302");
    }

    @Test
    void spreadIsAppliedInConversionWithScenarios() {
        assertThat(say(ALICE, "100 usd в gel")).contains("/spread 1,5");
        assertThat(say(ALICE, "/spread 1,5")).contains("Спред <b>1,5%</b> сохранён");
        String reply = say(ALICE, "100 долларов в лари");
        assertThat(reply).contains("100,00 USD = 271,28 GEL",
                "С учётом спреда 1,5%: ≈ <b>267,21 GEL</b> (−4,07 GEL)",
                "−3% → 259,19", "+3% → 275,22 GEL");
        assertThat(say(BOB, "100 usd в gel")).doesNotContain("С учётом спреда");
        assertThat(say(ALICE, "/spread 50")).contains("от 0 до 20%");
        assertThat(say(ALICE, "/spread")).contains("Текущий спред: <b>1,5%</b>");
    }

    @Test
    void snapshotsAreStoredOncePerCbrDateAndEveryRunForCrypto() {
        assertThat(recorder.record()).isEqualTo(5); // USD, EUR, CNY, GEL, BTC
        assertThat(recorder.record()).isEqualTo(1); // курс ЦБ на эту дату уже есть, BTC пишется снова
        assertThat(snapshots.countByCurrencyCode("USD")).isEqualTo(1);
        assertThat(snapshots.countByCurrencyCode("BTC")).isEqualTo(2);
    }

    @Test
    void unknownInput() {
        assertThat(say(ALICE, "/weather")).contains("не поддерживается");
        assertThat(say(ALICE, "как дела?")).contains("Не понял");
        assertThat(router.handleCallback(ALICE, "garbage").html()).contains("устарела");
        assertThat(say(ALICE, "/rate@TestBot usd")).contains("USD</b> 92,5051");
    }
}
