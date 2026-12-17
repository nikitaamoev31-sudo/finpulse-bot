package ru.amoev.finpulse.command;

import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.function.Supplier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import ru.amoev.finpulse.common.ApiUnavailableException;
import ru.amoev.finpulse.common.Formats;
import ru.amoev.finpulse.common.UserInputException;
import ru.amoev.finpulse.currency.CurrencyCatalog;
import ru.amoev.finpulse.history.HistoryService;

/**
 * Разбирает входящие сообщения и нажатия кнопок, вызывает команду,
 * превращает ошибки в понятные ответы и пишет историю. От Telegram не зависит.
 */
@Service
public class CommandRouter {

    /** Подписи кнопок главного меню → команды. */
    public static final Map<String, String> MENU = Map.of(
            "💱 Курсы", "rate",
            "📊 Разбор USD", "advice",
            "📈 График USD", "chart",
            "🔔 Уведомления", "alerts",
            "🕘 История", "history",
            "❓ Помощь", "help");

    static final String API_DOWN = "😔 Источник курсов сейчас недоступен. Попробуйте через минуту.";
    static final String INTERNAL = "Что-то пошло не так. Попробуйте ещё раз или откройте /help.";
    static final String TOO_FAST = "⏳ Слишком много запросов. Подождите минуту.";

    private static final Logger log = LoggerFactory.getLogger(CommandRouter.class);

    private final Map<String, Command> commands = new HashMap<>();
    private final Map<String, CallbackHandler> callbacks = new HashMap<>();
    private final ConvertCommand convert;
    private final RateCommand rate;
    private final CurrencyCatalog catalog;
    private final HistoryService history;
    private final RateLimiter limiter;

    public CommandRouter(List<Command> commandList, List<CallbackHandler> callbackList, ConvertCommand convert,
            RateCommand rate, CurrencyCatalog catalog, HistoryService history, RateLimiter limiter) {
        for (Command c : commandList) {
            commands.put(c.name(), c);
            c.aliases().forEach(a -> commands.put(a.toLowerCase(Locale.ROOT), c));
        }
        callbackList.forEach(h -> callbacks.put(h.callbackPrefix(), h));
        this.convert = convert;
        this.rate = rate;
        this.catalog = catalog;
        this.history = history;
        this.limiter = limiter;
    }

    public BotResponse handleText(long chatId, String rawText) {
        String text = rawText == null ? "" : rawText.trim();
        if (text.isEmpty()) {
            return BotResponse.text("Пришлите команду или сумму, например <code>100 usd</code>. Все команды — /help");
        }
        if (!limiter.tryAcquire(chatId)) {
            return BotResponse.text(TOO_FAST);
        }

        String menuCommand = MENU.get(text);
        if (menuCommand != null) {
            return run(chatId, commands.get(menuCommand), "");
        }

        if (text.startsWith("/")) {
            String[] parts = text.substring(1).split("\\s+", 2);
            String name = parts[0].replaceFirst("@.*$", "").toLowerCase(Locale.ROOT); // /rate@FinPulseBot
            String args = parts.length > 1 ? parts[1] : "";
            Command command = commands.get(name);
            if (command == null) {
                return BotResponse.text("Команда /" + Formats.html(name) + " не поддерживается. Все команды — /help");
            }
            return run(chatId, command, args);
        }

        // Свободный текст: «100 долларов в лари» → конвертер
        Optional<ConvertCommand.Request> conversion;
        try {
            conversion = convert.tryParse(text);
        } catch (UserInputException e) {
            return BotResponse.text(Formats.html(e.getMessage()));
        }
        if (conversion.isPresent()) {
            ConvertCommand.Request r = conversion.get();
            return execute(chatId, "convert", r.amount() + " " + r.from() + " " + r.to(), () -> convert.convert(chatId, r));
        }

        // Просто название валюты: «доллар», «btc» → курс
        String firstWord = text.split("\\s+")[0];
        if (!text.contains(" ") && catalog.resolve(firstWord).filter(c -> !"RUB".equals(c)).isPresent()) {
            return run(chatId, rate, text);
        }

        // Русские синонимы команд без слэша: «курс usd», «график евро»
        String[] parts = text.split("\\s+", 2);
        Command byWord = commands.get(parts[0].toLowerCase(Locale.ROOT));
        if (byWord != null) {
            return run(chatId, byWord, parts.length > 1 ? parts[1] : "");
        }

        return BotResponse.text("""
                Не понял 🤔 Примеры:
                • <code>100 usd в gel</code> — конвертация
                • <code>курс евро</code> — курс
                • /chart btc — график
                Все команды — /help""");
    }

    public BotResponse handleCallback(long chatId, String data) {
        if (data == null || !data.contains(":")) {
            return BotResponse.text("Кнопка устарела.");
        }
        if (!limiter.tryAcquire(chatId)) {
            return BotResponse.text(TOO_FAST);
        }
        String prefix = data.substring(0, data.indexOf(':'));
        String payload = data.substring(data.indexOf(':') + 1);
        CallbackHandler handler = callbacks.get(prefix);
        if (handler == null) {
            return BotResponse.text("Кнопка устарела.");
        }
        return execute(chatId, prefix, payload, () -> handler.handleCallback(chatId, payload), false);
    }

    private BotResponse run(long chatId, Command command, String args) {
        return execute(chatId, command.name(), args, () -> command.handle(chatId, args), command.recordsHistory());
    }

    private BotResponse execute(long chatId, String name, String args, Supplier<BotResponse> action) {
        return execute(chatId, name, args, action, true);
    }

    private BotResponse execute(long chatId, String name, String args,
            Supplier<BotResponse> action, boolean record) {
        boolean success = false;
        try {
            BotResponse response = action.get();
            success = true;
            return response;
        } catch (UserInputException e) {
            return BotResponse.text("⚠️ " + Formats.html(e.getMessage()));
        } catch (ApiUnavailableException e) {
            log.warn("Внешний API недоступен: {}", e.getMessage());
            return BotResponse.text(API_DOWN);
        } catch (RuntimeException e) {
            log.error("Ошибка в команде /{} для чата {}", name, chatId, e);
            return BotResponse.text(INTERNAL);
        } finally {
            if (record) {
                history.record(chatId, name, args, success);
            }
        }
    }
}
