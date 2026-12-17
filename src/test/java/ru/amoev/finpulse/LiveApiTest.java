package ru.amoev.finpulse;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import ru.amoev.finpulse.command.BotResponse;
import ru.amoev.finpulse.command.CommandRouter;

/**
 * Проверка против настоящих ЦБ РФ и CoinGecko. По умолчанию выключена,
 * в CI запускается отдельной задачей с LIVE_API=true. Сохраняет ответы и графики в target/live.
 */
@SpringBootTest
@ActiveProfiles("test")
@TestPropertySource(properties = {
        "finpulse.cbr.base-url=https://www.cbr.ru/scripts",
        "finpulse.cbr.mirror-url=https://www.cbr-xml-daily.ru",
        "finpulse.coingecko.base-url=https://api.coingecko.com/api/v3"
})
@EnabledIfEnvironmentVariable(named = "LIVE_API", matches = "true")
class LiveApiTest {

    @Autowired CommandRouter router;

    @Test
    void realApisWorkEndToEnd() throws Exception {
        Path out = Path.of("target/live");
        Files.createDirectories(out);
        StringBuilder log = new StringBuilder();

        for (String message : new String[] {"/rate", "/rate usd eur cny gel btc eth ton", "100 долларов в лари",
                "/convert 0,01 btc rub", "/currencies", "/advice usd", "/advice btc", "/advice gel"}) {
            String reply = router.handleText(1, message).html();
            log.append("> ").append(message).append('\n').append(reply).append("\n\n");
            assertThat(reply).doesNotContain("недоступен", "Что-то пошло не так");
        }

        for (String[] chart : new String[][] {{"/chart usd 90", "usd-90.png"}, {"/chart btc 30", "btc-30.png"}}) {
            BotResponse r = router.handleText(1, chart[0]);
            log.append("> ").append(chart[0]).append('\n').append(r.html()).append("\n\n");
            assertThat(r.hasImage()).as(r.html()).isTrue();
            Files.write(out.resolve(chart[1]), r.image());
        }
        Files.writeString(out.resolve("replies.txt"), log);
    }
}
