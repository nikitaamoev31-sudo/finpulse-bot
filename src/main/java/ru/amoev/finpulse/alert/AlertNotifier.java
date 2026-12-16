package ru.amoev.finpulse.alert;

/** Отправка сообщения по инициативе бота, а не в ответ на команду. */
public interface AlertNotifier {

    void notify(long chatId, String htmlText);
}
