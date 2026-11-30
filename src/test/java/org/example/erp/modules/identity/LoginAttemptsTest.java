package org.example.erp.modules.identity;

import org.example.erp.modules.identity.application.actions.LoginAttempts;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LoginAttemptsTest {
    private static final class TestClock extends Clock {
        private Instant now = Instant.parse("2026-01-01T00:00:00Z");

        void advance(Duration time) {
            now = now.plus(time);
        }

        @Override public Instant instant() { return now; }
        @Override public ZoneId getZone() { return ZoneOffset.UTC; }
        @Override public Clock withZone(ZoneId zone) { return this; }
    }

    private final TestClock clock = new TestClock();
    private final LoginAttempts attempts = new LoginAttempts(clock);

    private void fail(int times) {
        for (int i = 0; i < times; i++) attempts.recordFailure("aziz");
    }

    @Test
    void locksOnlyAfterTheFifthFailureAndOnlyThatUser() {
        fail(4);
        assertFalse(attempts.isLocked("aziz"));
        fail(1);
        assertTrue(attempts.isLocked("aziz"));
        assertFalse(attempts.isLocked("mira"));
    }

    @Test
    void unlocksAfterFifteenMinutesAndStartsCountingAgain() {
        fail(5);
        clock.advance(Duration.ofMinutes(14));
        assertTrue(attempts.isLocked("aziz"));
        clock.advance(Duration.ofMinutes(1));
        assertFalse(attempts.isLocked("aziz"));
        fail(1);
        assertFalse(attempts.isLocked("aziz"));
    }

    @Test
    void aSuccessfulLoginClearsTheCount() {
        fail(4);
        attempts.reset("aziz");
        fail(4);
        assertFalse(attempts.isLocked("aziz"));
    }
}
