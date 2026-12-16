package ru.amoev.finpulse.common;

/** Внешний источник данных недоступен или ответил неожиданно. */
public class ApiUnavailableException extends RuntimeException {

    public ApiUnavailableException(String message) {
        super(message);
    }

    public ApiUnavailableException(String message, Throwable cause) {
        super(message, cause);
    }
}
