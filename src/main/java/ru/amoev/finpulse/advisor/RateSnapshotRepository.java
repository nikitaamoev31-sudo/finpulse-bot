package ru.amoev.finpulse.advisor;

import java.time.LocalDate;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RateSnapshotRepository extends JpaRepository<RateSnapshot, Long> {

    boolean existsByCurrencyCodeAndRateDate(String currencyCode, LocalDate rateDate);

    List<RateSnapshot> findByCurrencyCodeAndRateDateGreaterThanEqualOrderByFetchedAt(String currencyCode, LocalDate from);

    long countByCurrencyCode(String currencyCode);
}
