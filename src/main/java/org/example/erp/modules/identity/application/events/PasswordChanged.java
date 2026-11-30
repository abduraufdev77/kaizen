package org.example.erp.modules.identity.application.events;

import org.example.erp.platform.BaseIntegrationEvent;

import java.util.Map;

/** A user changed their own password. Neither the old nor the new password is included. */
public final class PasswordChanged extends BaseIntegrationEvent {
    private final long userId;
    private final String username;

    public PasswordChanged(long userId, String username) {
        super(username, null);
        this.userId = userId;
        this.username = username;
    }

    public long userId() {
        return userId;
    }

    public String username() {
        return username;
    }

    @Override
    public String eventName() {
        return "identity.password-changed";
    }

    @Override
    public Map<String, Object> payload() {
        return Map.of("userId", userId, "username", username);
    }
}
