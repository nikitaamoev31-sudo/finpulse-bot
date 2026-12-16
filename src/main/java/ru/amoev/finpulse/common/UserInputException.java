package ru.amoev.finpulse.common;

/** Ошибка во вводе пользователя — текст сообщения показывается ему как есть. */
public class UserInputException extends RuntimeException {

    public UserInputException(String message) {
        super(message);
    }
}
