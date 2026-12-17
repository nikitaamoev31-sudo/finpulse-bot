package ru.amoev.finpulse.command;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Test;
import ru.amoev.finpulse.config.FinPulseProperties;

class RateLimiterTest {

    static class MutableClock extends Clock {
        Instant now = Instant.parse("2026-12-17T10:00:00Z");
        @Override public ZoneOffset getZone() { return ZoneOffset.UTC; }
        @Override public Clock withZone(java.time.ZoneId zone) { return this; }
        @Override public Instant instant() { return now; }
    }

    @Test
    void limitsPerChatWithinSlidingMinute() {
        MutableClock clock = new MutableClock();
        FinPulseProperties props = new FinPulseProperties(null, null, null, null, null, null,
                new FinPulseProperties.RateLimit(2), null);
        RateLimiter limiter = new RateLimiter(clock, props);

        assertThat(limiter.tryAcquire(1)).isTrue();
        assertThat(limiter.tryAcquire(1)).isTrue();
        assertThat(limiter.tryAcquire(1)).isFalse();
        assertThat(limiter.tryAcquire(2)).isTrue();

        clock.now = clock.now.plus(Duration.ofSeconds(61));
        assertThat(limiter.tryAcquire(1)).isTrue();
    }
}
