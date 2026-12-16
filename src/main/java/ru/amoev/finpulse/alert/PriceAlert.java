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

    @Column(nullable = false, precision = 24, scale = 8)
    private BigDecimal threshold;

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
