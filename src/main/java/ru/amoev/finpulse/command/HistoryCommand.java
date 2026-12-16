package ru.amoev.finpulse.command;

import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import ru.amoev.finpulse.common.Formats;
import ru.amoev.finpulse.history.HistoryService;
import ru.amoev.finpulse.history.RequestLog;

@Component
@Order(7)
public class HistoryCommand implements Command {

    private static final DateTimeFormatter TIME =
            DateTimeFormatter.ofPattern("dd.MM HH:mm").withZone(ZoneId.of("Europe/Moscow"));

    private final HistoryService history;

    public HistoryCommand(HistoryService history) {
        this.history = history;
    }

    @Override
    public String name() {
        return "history";
    }

    @Override
    public List<String> aliases() {
        return List.of("история");
    }

    @Override
    public String description() {
        return "мои последние запросы";
    }

    @Override
    public boolean recordsHistory() {
        return false;
    }

    @Override
    public BotResponse handle(long chatId, String args) {
        List<RequestLog> entries = history.latest(chatId, 10);
        if (entries.isEmpty()) {
            return BotResponse.text("История пуста. Попробуйте /rate или <code>100 usd в rub</code>");
        }
        StringBuilder sb = new StringBuilder("🕘 <b>Последние запросы</b> (МСК)\n\n");
        for (RequestLog e : entries) {
            sb.append(e.isSuccess() ? "✅ " : "❌ ")
                    .append(TIME.format(e.getCreatedAt())).append("  /").append(e.getCommand());
            if (e.getArguments() != null) {
                sb.append(' ').append(Formats.html(e.getArguments()));
            }
            sb.append('\n');
        }
        return BotResponse.text(sb.toString().trim());
    }
}
