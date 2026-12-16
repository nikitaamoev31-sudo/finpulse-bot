package ru.amoev.finpulse.command;

import java.util.List;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import ru.amoev.finpulse.common.Formats;

@Component
@Order(9)
public class HelpCommand implements Command {

    private final ObjectProvider<Command> commands;

    public HelpCommand(ObjectProvider<Command> commands) {
        this.commands = commands;
    }

    @Override
    public String name() {
        return "help";
    }

    @Override
    public List<String> aliases() {
        return List.of("помощь");
    }

    @Override
    public String description() {
        return "все команды";
    }

    @Override
    public boolean recordsHistory() {
        return false;
    }

    @Override
    public BotResponse handle(long chatId, String args) {
        StringBuilder sb = new StringBuilder("📖 <b>Команды</b>\n\n");
        for (Command c : commands.orderedStream().toList()) {
            if (c instanceof StartCommand || c instanceof HelpCommand) {
                continue;
            }
            sb.append("/").append(c.name()).append(" — ").append(c.description()).append('\n');
            if (!c.example().equals("/" + c.name())) {
                sb.append("   <code>").append(Formats.html(c.example())).append("</code>\n");
            }
        }
        sb.append("""

                Конвертировать можно и без команды: <code>250 евро в рубли</code>, <code>0,5 btc</code>.
                Валюты понимаю по коду (usd), символу ($) и названию (доллар).""");
        return BotResponse.text(sb.toString());
    }
}
