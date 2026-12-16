package ru.amoev.finpulse.command;

/** Обработчик нажатий на inline-кнопки: данные вида «prefix:payload». */
public interface CallbackHandler {

    String callbackPrefix();

    BotResponse handleCallback(long chatId, String payload);
}
