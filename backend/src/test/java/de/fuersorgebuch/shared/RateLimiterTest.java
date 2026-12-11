package de.fuersorgebuch.shared;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Test;

class RateLimiterTest {

    static final class MutableClock extends Clock {
        Instant now = Instant.parse("2026-01-01T00:00:00Z");
        @Override public ZoneOffset getZone() { return ZoneOffset.UTC; }
        @Override public Clock withZone(java.time.ZoneId zone) { return this; }
        @Override public Instant instant() { return now; }
    }

    @Test
    void blocksAfterMaxAttemptsAndResetsAfterWindow() {
        MutableClock clock = new MutableClock();
        RateLimiter limiter = new RateLimiter(3, Duration.ofMinutes(15), clock);
        for (int i = 0; i < 3; i++) {
            limiter.acquire("login:1.2.3.4");
        }
        assertThatThrownBy(() -> limiter.acquire("login:1.2.3.4")).isInstanceOf(ApiException.TooManyRequests.class);
        assertThatCode(() -> limiter.acquire("login:5.6.7.8")).doesNotThrowAnyException();
        clock.now = clock.now.plus(Duration.ofMinutes(15));
        assertThatCode(() -> limiter.acquire("login:1.2.3.4")).doesNotThrowAnyException();
    }
}
