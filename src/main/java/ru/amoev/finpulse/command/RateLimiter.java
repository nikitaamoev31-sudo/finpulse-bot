package ru.amoev.finpulse.command;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.stereotype.Component;
import ru.amoev.finpulse.config.FinPulseProperties;

/** Скользящее окно в минуту на чат — защита внешних API и бота от флуда. */
@Component
public class RateLimiter {

    private static final Duration WINDOW = Duration.ofMinutes(1);

    private final Map<Long, Deque<Instant>> requests = new ConcurrentHashMap<>();
    private final Clock clock;
    private final int limit;

    public RateLimiter(Clock clock, FinPulseProperties properties) {
        this.clock = clock;
        this.limit = properties.rateLimit().requestsPerMinute();
    }

    public boolean tryAcquire(long chatId) {
        Instant now = clock.instant();
        Deque<Instant> window = requests.computeIfAbsent(chatId, id -> new ArrayDeque<>());
        synchronized (window) {
            while (!window.isEmpty() && window.peekFirst().isBefore(now.minus(WINDOW))) {
                window.pollFirst();
            }
            if (window.size() >= limit) {
                return false;
            }
            window.addLast(now);
            return true;
        }
    }
}
