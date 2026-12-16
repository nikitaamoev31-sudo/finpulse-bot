package ru.amoev.finpulse.command;

import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

@Component
@Order(0)
public class StartCommand implements Command {

    @Override
    public String name() {
        return "start";
    }

    @Override
    public String description() {
        return "начать";
    }

    @Override
    public boolean recordsHistory() {
        return false;
    }

    @Override
    public BotResponse handle(long chatId, String args) {
        return BotResponse.text("""
                👋 <b>FinPulse</b> — финансовый пульс в Telegram.

                Курсы ЦБ РФ и криптовалют, конвертер, графики и уведомления о курсе.

                Попробуйте:
                • /rate — главные курсы
                • <code>100 долларов в лари</code> — просто напишите сумму
                • /chart usd — график за месяц
                • /alert usd &gt; 95 — сообщу, когда курс дойдёт до порога

                Все команды — /help""").withMainMenu();
    }
}
