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

                Курсы ЦБ РФ и криптовалют, разбор курса по статистике, конвертер с учётом комиссии, графики и уведомления.

                Попробуйте:
                • /rate — главные курсы
                • <code>100 долларов в лари</code> — просто напишите сумму
                • /advice usd — разбор: курс против среднего за 7/14/30 дней
                • /chart usd — график за месяц
                • /alert usd ниже среднего — сообщу, когда станет дешевле обычного
                • /spread 1,5 — учитывать комиссию обменника

                Все команды — /help""").withMainMenu();
    }
}
