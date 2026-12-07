package org.example.erp.modules.identity.application.actions;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Locks an account for a while after several wrong passwords in a row. Counts are kept in memory,
 * so they are cleared when the application restarts.
 */
public final class LoginAttempts {
    public static final int MAX_FAILURES = 5;
    public static final Duration LOCK_TIME = Duration.ofMinutes(15);

    private record State(int failures, Instant lockedUntil) {}

    private final Map<String, State> states = new ConcurrentHashMap<>();
    private final Clock clock;

    public LoginAttempts(Clock clock) {
        this.clock = clock;
    }

    public boolean isLocked(String username) {
        State state = states.get(username);
        return state != null && state.lockedUntil() != null && clock.instant().isBefore(state.lockedUntil());
    }

    public void recordFailure(String username) {
        states.compute(username, (name, state) -> {
            Instant now = clock.instant();
            boolean expired = state != null && state.lockedUntil() != null && !now.isBefore(state.lockedUntil());
            int failures = state == null || expired ? 1 : state.failures() + 1;
            return new State(failures, failures >= MAX_FAILURES ? now.plus(LOCK_TIME) : null);
        });
    }

    public void reset(String username) {
        states.remove(username);
    }
}
