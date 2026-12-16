package ru.amoev.finpulse.bot;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.telegram.telegrambots.client.okhttp.OkHttpTelegramClient;
import org.telegram.telegrambots.meta.generics.TelegramClient;
import ru.amoev.finpulse.config.FinPulseProperties;

@Configuration
@ConditionalOnProperty(prefix = "finpulse.telegram", name = "enabled", havingValue = "true")
public class TelegramConfig {

    @Bean
    TelegramClient telegramClient(FinPulseProperties properties) {
        String token = properties.telegram().token();
        if (token == null || token.isBlank()) {
            throw new IllegalStateException(
                    "Не задан TELEGRAM_BOT_TOKEN. Получите токен у @BotFather и укажите его в .env");
        }
        return new OkHttpTelegramClient(token);
    }
}
