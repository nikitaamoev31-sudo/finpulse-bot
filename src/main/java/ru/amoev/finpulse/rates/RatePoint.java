package ru.amoev.finpulse.rates;

import java.math.BigDecimal;
import java.time.LocalDate;

public record RatePoint(LocalDate date, BigDecimal rubPerUnit) {}
