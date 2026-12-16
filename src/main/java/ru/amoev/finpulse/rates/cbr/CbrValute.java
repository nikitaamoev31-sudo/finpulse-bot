package ru.amoev.finpulse.rates.cbr;

import java.math.BigDecimal;

/** Валюта из ежедневной выгрузки ЦБ. {@code id} нужен для запроса динамики. */
public record CbrValute(String id, String code, String name, BigDecimal rubPerUnit) {}
