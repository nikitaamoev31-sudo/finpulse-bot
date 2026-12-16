package ru.amoev.finpulse.history;

import java.util.List;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RequestLogRepository extends JpaRepository<RequestLog, Long> {

    List<RequestLog> findByChatIdOrderByIdDesc(long chatId, Limit limit);
}
