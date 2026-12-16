package ru.amoev.finpulse.history;

import java.time.Clock;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class HistoryService {

    private static final Logger log = LoggerFactory.getLogger(HistoryService.class);

    private final RequestLogRepository repository;
    private final Clock clock;

    public HistoryService(RequestLogRepository repository, Clock clock) {
        this.repository = repository;
        this.clock = clock;
    }

    /** Сбой записи истории не должен мешать пользователю получить ответ. */
    @Transactional
    public void record(long chatId, String command, String arguments, boolean success) {
        try {
            repository.save(new RequestLog(chatId, command, arguments, success, clock.instant()));
        } catch (RuntimeException e) {
            log.error("Не удалось сохранить запрос в историю", e);
        }
    }

    @Transactional(readOnly = true)
    public List<RequestLog> latest(long chatId, int limit) {
        return repository.findByChatIdOrderByIdDesc(chatId, Limit.of(limit));
    }
}
