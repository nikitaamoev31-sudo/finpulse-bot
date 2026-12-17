package ru.amoev.finpulse.advisor;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

@Entity
@Table(name = "rate_snapshot")
public class RateSnapshot {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "currency_code", nullable = false, length = 10)
    private String currencyCode;

    @Column(name = "rub_per_unit", nullable = false, precision = 24, scale = 8)
    private BigDecimal rubPerUnit;

    @Column(name = "rate_date", nullable = false)
    private LocalDate rateDate;

    @Column(nullable = false, length = 20)
    private String source;

    @Column(name = "fetched_at", nullable = false)
    private Instant fetchedAt;

    protected RateSnapshot() {}

    public RateSnapshot(String currencyCode, BigDecimal rubPerUnit, LocalDate rateDate, String source, Instant fetchedAt) {
        this.currencyCode = currencyCode;
        this.rubPerUnit = rubPerUnit;
        this.rateDate = rateDate;
        this.source = source;
        this.fetchedAt = fetchedAt;
    }

    public String getCurrencyCode() {
        return currencyCode;
    }

    public BigDecimal getRubPerUnit() {
        return rubPerUnit;
    }

    public LocalDate getRateDate() {
        return rateDate;
    }

    public Instant getFetchedAt() {
        return fetchedAt;
    }
}
