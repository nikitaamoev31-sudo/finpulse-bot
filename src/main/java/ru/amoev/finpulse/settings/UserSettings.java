package ru.amoev.finpulse.settings;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;

@Entity
@Table(name = "user_settings")
public class UserSettings {

    @Id
    @Column(name = "chat_id")
    private Long chatId;

    @Column(name = "spread_percent", nullable = false, precision = 6, scale = 3)
    private BigDecimal spreadPercent;

    protected UserSettings() {}

    public UserSettings(long chatId, BigDecimal spreadPercent) {
        this.chatId = chatId;
        this.spreadPercent = spreadPercent;
    }

    public BigDecimal getSpreadPercent() {
        return spreadPercent;
    }

    public void setSpreadPercent(BigDecimal spreadPercent) {
        this.spreadPercent = spreadPercent;
    }
}
