package org.example.erp.modules.identity.domain;

import lombok.Getter;

@Getter
public final class UserAccount {
    private final Long id;
    private final String username;
    private String passwordHash;
    private String fullName;
    private Role role;
    private boolean active;
    /** Copied into every login token. Raising it makes all tokens issued before invalid. */
    private int tokenVersion;

    private UserAccount(Long id, String username, String passwordHash, String fullName, Role role, boolean active, int tokenVersion) {
        this.id = id;
        this.username = username;
        this.passwordHash = passwordHash;
        this.fullName = fullName;
        this.role = role;
        this.active = active;
        this.tokenVersion = tokenVersion;
    }

    public static UserAccount register(String username, String passwordHash, String fullName, Role role) {
        return new UserAccount(null, username, passwordHash, fullName, role, true, 0);
    }

    public static UserAccount restore(Long id, String username, String passwordHash, String fullName, Role role, boolean active,
                                      int tokenVersion) {
        return new UserAccount(id, username, passwordHash, fullName, role, active, tokenVersion);
    }

    public void updateProfile(String fullName, Role role) {
        this.fullName = fullName;
        this.role = role;
    }

    /** A new password ends every session opened with the old one. */
    public void changePasswordHash(String passwordHash) {
        this.passwordHash = passwordHash;
        this.tokenVersion++;
    }

    public void activate() {
        this.active = true;
    }

    public void deactivate() {
        this.active = false;
    }
}
