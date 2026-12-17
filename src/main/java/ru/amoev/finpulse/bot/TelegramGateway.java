package ru.amoev.finpulse.bot;

import java.io.ByteArrayInputStream;
import java.util.Arrays;
import java.util.List;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import org.telegram.telegrambots.meta.api.methods.send.SendMessage;
import org.telegram.telegrambots.meta.api.methods.send.SendPhoto;
import org.telegram.telegrambots.meta.api.objects.InputFile;
import org.telegram.telegrambots.meta.api.objects.replykeyboard.InlineKeyboardMarkup;
import org.telegram.telegrambots.meta.api.objects.replykeyboard.ReplyKeyboard;
import org.telegram.telegrambots.meta.api.objects.replykeyboard.ReplyKeyboardMarkup;
import org.telegram.telegrambots.meta.api.objects.replykeyboard.buttons.InlineKeyboardButton;
import org.telegram.telegrambots.meta.api.objects.replykeyboard.buttons.InlineKeyboardRow;
import org.telegram.telegrambots.meta.api.objects.replykeyboard.buttons.KeyboardButton;
import org.telegram.telegrambots.meta.api.objects.replykeyboard.buttons.KeyboardRow;
import org.telegram.telegrambots.meta.exceptions.TelegramApiException;
import org.telegram.telegrambots.meta.generics.TelegramClient;
import ru.amoev.finpulse.alert.AlertNotifier;
import ru.amoev.finpulse.command.BotResponse;

/** Превращает BotResponse в вызовы Telegram Bot API. */
@Component
@ConditionalOnProperty(prefix = "finpulse.telegram", name = "enabled", havingValue = "true")
public class TelegramGateway implements AlertNotifier {

    private final TelegramClient client;

    public TelegramGateway(TelegramClient client) {
        this.client = client;
    }

    public void send(long chatId, BotResponse response) throws TelegramApiException {
        ReplyKeyboard markup = markup(response);
        if (response.hasImage()) {
            client.execute(SendPhoto.builder()
                    .chatId(chatId)
                    .photo(new InputFile(new ByteArrayInputStream(response.image()), "chart.png"))
                    .caption(response.html())
                    .parseMode("HTML")
                    .replyMarkup(markup)
                    .build());
        } else {
            client.execute(SendMessage.builder()
                    .chatId(chatId)
                    .text(response.html())
                    .parseMode("HTML")
                    .disableWebPagePreview(true)
                    .replyMarkup(markup)
                    .build());
        }
    }

    @Override
    public void notify(long chatId, String htmlText) {
        try {
            send(chatId, BotResponse.text(htmlText));
        } catch (TelegramApiException e) {
            throw new IllegalStateException("Telegram не принял сообщение", e);
        }
    }

    private static ReplyKeyboard markup(BotResponse response) {
        if (response.mainMenu()) {
            return ReplyKeyboardMarkup.builder()
                    .keyboard(List.of(
                            row("💱 Курсы", "📊 Разбор USD", "📈 График USD"),
                            row("🔔 Уведомления", "🕘 История", "❓ Помощь")))
                    .resizeKeyboard(true)
                    .build();
        }
        if (response.buttons().isEmpty()) {
            return null;
        }
        List<InlineKeyboardRow> rows = response.buttons().stream()
                .map(r -> new InlineKeyboardRow(r.stream()
                        .map(b -> InlineKeyboardButton.builder().text(b.text()).callbackData(b.callbackData()).build())
                        .toList()))
                .toList();
        return InlineKeyboardMarkup.builder().keyboard(rows).build();
    }

    private static KeyboardRow row(String... labels) {
        return new KeyboardRow(Arrays.stream(labels)
                .map(l -> KeyboardButton.builder().text(l).build())
                .toList());
    }
}
