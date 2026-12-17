package ru.amoev.finpulse.alert;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import ru.amoev.finpulse.common.Formats;

@Entity
@Table(name = "price_alert")
public class PriceAlert {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "chat_id", nullable = false)
    private long chatId;

    @Column(name = "currency_code", nullable = false, length = 10)
    private String currencyCode;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private AlertDirection direction;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private AlertMode mode = AlertMode.THRESHOLD;

    /** Для THRESHOLD: порог в рублях. */
    @Column(precision = 24, scale = 8)
    private BigDecimal threshold;

    /** Для AVERAGE: период среднего (7, 14, 30) и отклонение от него в процентах. */
    @Column(name = "period_days")
    private Integer periodDays;

    @Column(name = "offset_percent", precision = 6, scale = 3)
    private BigDecimal offsetPercent;

    @Column(nullable = false)
    private boolean active;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "triggered_at")
    private Instant triggeredAt;

    protected PriceAlert() {}

    public PriceAlert(long chatId, String currencyCode, AlertDirection direction, BigDecimal threshold, Instant now) {
        this.chatId = chatId;
        this.currencyCode = currencyCode;
        this.direction = direction;
        this.threshold = threshold;
        this.active = true;
        this.createdAt = now;
    }

    public static PriceAlert relativeToAverage(long chatId, String currencyCode, AlertDirection direction,
            int periodDays, BigDecimal offsetPercent, Instant now) {
        PriceAlert alert = new PriceAlert(chatId, currencyCode, direction, null, now);
        alert.mode = AlertMode.AVERAGE;
        alert.periodDays = periodDays;
        alert.offsetPercent = offsetPercent;
        return alert;
    }

    /** Порог для текущего среднего: среднее −/+ отклонение. */
    public BigDecimal targetFor(BigDecimal average) {
        BigDecimal factor = BigDecimal.ONE.add((direction == AlertDirection.BELOW
                ? offsetPercent.negate() : offsetPercent).movePointLeft(2));
        return average.multiply(factor);
    }

    /** «USD ≥ 95,00 ₽» или «USD ≤ среднего за 14 дн. −1%» */
    public String describe() {
        if (mode == AlertMode.THRESHOLD) {
            return currencyCode + " " + direction.sign() + " " + Formats.amount(threshold) + " ₽";
        }
        String offset = offsetPercent.signum() == 0 ? ""
                : " " + (direction == AlertDirection.BELOW ? "−" : "+")
                        + offsetPercent.stripTrailingZeros().toPlainString().replace('.', ',') + "%";
        return currencyCode + " " + direction.sign() + " среднего за " + periodDays + " дн." + offset;
    }

    public void trigger(Instant now) {
        this.active = false;
        this.triggeredAt = now;
    }

    public Long getId() {
        return id;
    }

    public long getChatId() {
        return chatId;
    }

    public String getCurrencyCode() {
        return currencyCode;
    }

    public AlertDirection getDirection() {
        return direction;
    }

    public AlertMode getMode() {
        return mode;
    }

    public Integer getPeriodDays() {
        return periodDays;
    }

    public BigDecimal getOffsetPercent() {
        return offsetPercent;
    }

    public BigDecimal getThreshold() {
        return threshold;
    }

    public boolean isActive() {
        return active;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getTriggeredAt() {
        return triggeredAt;
    }
}
