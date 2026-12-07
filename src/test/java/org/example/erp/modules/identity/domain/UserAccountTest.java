package org.example.erp.modules.identity.domain;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class UserAccountTest {
    private final UserAccount user = UserAccount.restore(3L, "aziz", "old-hash", "Aziz", Role.ACCOUNTANT, true, 4);

    @Test
    void aNewUserStartsAtTokenVersionZero() {
        assertEquals(0, UserAccount.register("new", "hash", null, Role.MANAGER).getTokenVersion());
    }

    @Test
    void changingThePasswordRaisesTheTokenVersion() {
        user.changePasswordHash("new-hash");

        assertEquals("new-hash", user.getPasswordHash());
        assertEquals(5, user.getTokenVersion());
    }

    @Test
    void otherChangesKeepTheTokenVersion() {
        user.updateProfile("Aziz K.", Role.MANAGER);
        user.deactivate();
        user.activate();

        assertEquals(4, user.getTokenVersion());
    }
}
