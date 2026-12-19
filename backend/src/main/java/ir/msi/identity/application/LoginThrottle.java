package ir.msi.identity.application;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

/**
 * Slows password guessing: 5 attempts per phone and client address in 15 minutes.
 * In memory, so it is per server instance and resets on restart.
 */
@Component
public class LoginThrottle {

    static final int MAX_ATTEMPTS = 5;
    static final Duration WINDOW = Duration.ofMinutes(15);

    private record Attempts(int count, Instant windowStart) {
    }

    private final Map<String, Attempts> attempts = new ConcurrentHashMap<>();
    private final Clock clock;

    @Autowired
    public LoginThrottle() {
        this(Clock.systemUTC());
    }

    LoginThrottle(Clock clock) {
        this.clock = clock;
    }

    /** Counts this attempt atomically, so parallel requests cannot slip past the limit. */
    public boolean tryAcquire(String key) {
        Instant now = clock.instant();
        Instant expired = now.minus(WINDOW);
        if (attempts.size() > 10_000) {
            attempts.values().removeIf(a -> a.windowStart().isBefore(expired));
        }
        Attempts current = attempts.compute(key, (k, old) ->
                old == null || old.windowStart().isBefore(expired)
                        ? new Attempts(1, now)
                        : new Attempts(Math.min(old.count() + 1, MAX_ATTEMPTS + 1), old.windowStart()));
        return current.count() <= MAX_ATTEMPTS;
    }

    public void reset(String key) {
        attempts.remove(key);
    }
}
