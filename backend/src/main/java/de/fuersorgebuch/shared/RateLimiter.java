package de.fuersorgebuch.shared;

import java.time.Clock;
import java.time.Duration;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Einfaches Festfenster-Limit im Speicher. Reicht für eine Instanz.
 * Bei mehreren Instanzen in PostgreSQL verlagern.
 */
public class RateLimiter {

    private record Window(long startMillis, int count) {
    }

    private final int maxAttempts;
    private final long windowMillis;
    private final Clock clock;
    private final ConcurrentHashMap<String, Window> windows = new ConcurrentHashMap<>();

    public RateLimiter(int maxAttempts, Duration window, Clock clock) {
        this.maxAttempts = maxAttempts;
        this.windowMillis = window.toMillis();
        this.clock = clock;
    }

    /** Zählt einen Versuch. Wirft {@link ApiException.TooManyRequests}, wenn das Limit erreicht ist. */
    public void acquire(String key) {
        long now = clock.millis();
        Window w = windows.compute(key, (k, old) -> {
            if (old == null || now - old.startMillis() >= windowMillis) {
                return new Window(now, 1);
            }
            return new Window(old.startMillis(), old.count() + 1);
        });
        if (w.count() > maxAttempts) {
            throw new ApiException.TooManyRequests("RATE_LIMITED");
        }
        if (windows.size() > 100_000) {
            windows.entrySet().removeIf(e -> now - e.getValue().startMillis() >= windowMillis);
        }
    }

    public void reset(String key) {
        windows.remove(key);
    }
}
