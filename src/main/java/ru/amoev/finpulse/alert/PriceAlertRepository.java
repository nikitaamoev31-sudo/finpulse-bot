package ru.amoev.finpulse.alert;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PriceAlertRepository extends JpaRepository<PriceAlert, Long> {

    List<PriceAlert> findByChatIdAndActiveTrueOrderById(long chatId);

    List<PriceAlert> findByActiveTrue();

    long countByChatIdAndActiveTrue(long chatId);

    Optional<PriceAlert> findByIdAndChatId(long id, long chatId);
}
