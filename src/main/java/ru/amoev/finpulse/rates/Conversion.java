package ru.amoev.finpulse.rates;

import java.math.BigDecimal;

/** Результат конвертации {@code amount from → result to}; {@code rate} — сколько {@code to} за 1 {@code from}. */
public record Conversion(BigDecimal amount, Quote from, Quote to, BigDecimal result, BigDecimal rate) {}
