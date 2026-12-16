package ru.amoev.finpulse.command;

import java.util.List;

public interface Command {

    /** Имя без слэша: rate → /rate */
    String name();

    /** Синонимы без слэша, например «курс». */
    default List<String> aliases() {
        return List.of();
    }

    /** Описание для меню Telegram и /help. */
    String description();

    /** Пример вызова для /help. */
    default String example() {
        return "/" + name();
    }

    /** Записывать ли вызов в историю запросов. */
    default boolean recordsHistory() {
        return true;
    }

    BotResponse handle(long chatId, String args);
}
