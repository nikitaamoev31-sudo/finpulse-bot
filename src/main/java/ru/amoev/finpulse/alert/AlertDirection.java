package ru.amoev.finpulse.alert;

import java.math.BigDecimal;

public enum AlertDirection {
    ABOVE("≥"),
    BELOW("≤");

    private final String sign;

    AlertDirection(String sign) {
        this.sign = sign;
    }

    public String sign() {
        return sign;
    }

    public boolean isMet(BigDecimal current, BigDecimal threshold) {
        int cmp = current.compareTo(threshold);
        return this == ABOVE ? cmp >= 0 : cmp <= 0;
    }
}
