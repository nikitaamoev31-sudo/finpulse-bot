package ru.amoev.finpulse.alert;

public enum AlertMode {
    /** Курс пересёк фиксированный порог в рублях. */
    THRESHOLD,
    /** Курс отклонился от среднего за N дней на заданный процент. */
    AVERAGE
}
