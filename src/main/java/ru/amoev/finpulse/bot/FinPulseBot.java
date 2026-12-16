package ru.amoev.finpulse.bot;

import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import org.telegram.telegrambots.longpolling.BotSession;
import org.telegram.telegrambots.longpolling.interfaces.LongPollingUpdateConsumer;
import org.telegram.telegrambots.longpolling.starter.AfterBotRegistration;
import org.telegram.telegrambots.longpolling.starter.SpringLongPollingBot;
import org.telegram.telegrambots.longpolling.util.LongPollingSingleThreadUpdateConsumer;
import org.telegram.telegrambots.meta.api.methods.AnswerCallbackQuery;
import org.telegram.telegrambots.meta.api.methods.commands.SetMyCommands;
import org.telegram.telegrambots.meta.api.objects.CallbackQuery;
import org.telegram.telegrambots.meta.api.objects.Update;
import org.telegram.telegrambots.meta.api.objects.commands.BotCommand;
import org.telegram.telegrambots.meta.exceptions.TelegramApiException;
import org.telegram.telegrambots.meta.generics.TelegramClient;
import ru.amoev.finpulse.command.BotResponse;
import ru.amoev.finpulse.command.Command;
import ru.amoev.finpulse.command.CommandRouter;
import ru.amoev.finpulse.config.FinPulseProperties;

/** Long polling: получает сообщения и нажатия кнопок, отдаёт их роутеру и отправляет ответ. */
@Component
@ConditionalOnProperty(prefix = "finpulse.telegram", name = "enabled", havingValue = "true")
public class FinPulseBot implements SpringLongPollingBot, LongPollingSingleThreadUpdateConsumer {

    private static final Logger log = LoggerFactory.getLogger(FinPulseBot.class);

    private final String token;
    private final CommandRouter router;
    private final TelegramGateway gateway;
    private final TelegramClient client;
    private final ObjectProvider<Command> commands;

    public FinPulseBot(FinPulseProperties properties, CommandRouter router, TelegramGateway gateway,
            TelegramClient client, ObjectProvider<Command> commands) {
        this.token = properties.telegram().token();
        this.router = router;
        this.gateway = gateway;
        this.client = client;
        this.commands = commands;
    }

    @Override
    public String getBotToken() {
        return token;
    }

    @Override
    public LongPollingUpdateConsumer getUpdatesConsumer() {
        return this;
    }

    @Override
    public void consume(Update update) {
        try {
            if (update.hasCallbackQuery()) {
                CallbackQuery query = update.getCallbackQuery();
                client.execute(AnswerCallbackQuery.builder().callbackQueryId(query.getId()).build());
                long chatId = query.getMessage().getChatId();
                gateway.send(chatId, router.handleCallback(chatId, query.getData()));
            } else if (update.hasMessage() && update.getMessage().hasText()) {
                long chatId = update.getMessage().getChatId();
                BotResponse response = router.handleText(chatId, update.getMessage().getText());
                gateway.send(chatId, response);
            }
        } catch (TelegramApiException e) {
            log.warn("Не удалось ответить в Telegram: {}", e.getMessage());
        } catch (RuntimeException e) {
            log.error("Необработанная ошибка при обработке обновления", e);
        }
    }

    /** Меню команд в клиенте Telegram (кнопка «/» рядом с полем ввода). */
    @AfterBotRegistration
    public void afterRegistration(BotSession session) {
        List<BotCommand> menu = commands.orderedStream()
                .map(c -> new BotCommand(c.name(), c.description()))
                .toList();
        try {
            client.execute(SetMyCommands.builder().commands(menu).build());
            log.info("Бот запущен, команд в меню: {}", menu.size());
        } catch (TelegramApiException e) {
            log.warn("Не удалось установить меню команд: {}", e.getMessage());
        }
    }
}
