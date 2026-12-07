package org.example.erp.modules.identity.application;

import org.example.erp.modules.identity.application.actions.ChangeOwnPassword;
import org.example.erp.modules.identity.application.commands.ChangeOwnPasswordCommand;
import org.example.erp.modules.identity.application.contracts.PasswordHasher;
import org.example.erp.modules.identity.application.contracts.TokenService;
import org.example.erp.modules.identity.application.events.PasswordChanged;
import org.example.erp.modules.identity.domain.Role;
import org.example.erp.modules.identity.domain.UserAccount;
import org.example.erp.modules.identity.domain.UserAccountRepository;
import org.example.erp.platform.BusinessRuleException;
import org.example.erp.platform.IntegrationEvent;
import org.example.erp.platform.NotFoundException;
import org.example.erp.platform.TransactionRunner;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Supplier;

import static org.junit.jupiter.api.Assertions.*;

class ChangeOwnPasswordTest {
    /** "Hashes" by prefixing, so the test can see which password is stored. */
    private static final PasswordHasher HASHER = new PasswordHasher() {
        @Override
        public String hash(String raw) {
            return "hashed:" + raw;
        }

        @Override
        public boolean matches(String raw, String hash) {
            return hash.equals(hash(raw));
        }
    };

    private static final TransactionRunner NO_TX = new TransactionRunner() {
        @Override
        public <T> T run(Supplier<T> work) {
            return work.get();
        }
    };

    /** Encodes the claims in the token itself, so a test can read them back. */
    private static final TokenService TOKENS = new TokenService() {
        @Override
        public String issue(String username, int version) {
            return username + ":" + version;
        }

        @Override
        public Optional<TokenClaims> parse(String token) {
            String[] parts = token.split(":");
            return Optional.of(new TokenClaims(parts[0], Integer.parseInt(parts[1])));
        }
    };

    private final InMemoryUsers users = new InMemoryUsers();
    private final List<IntegrationEvent> published = new ArrayList<>();
    private final ChangeOwnPassword change = new ChangeOwnPassword(users, HASHER, TOKENS, published::add, NO_TX);

    ChangeOwnPasswordTest() {
        users.save(UserAccount.restore(5L, "mira", HASHER.hash("old-password"), "Mira", Role.MANAGER, true, 0));
    }

    @Test
    void storesTheNewPasswordHashAndPublishesAnEventWithoutAnyPassword() {
        var result = change.handle(new ChangeOwnPasswordCommand("mira", "old-password", "new-password"));

        assertEquals("mira:1", result.token(), "a token for the new version, so this session goes on");
        assertEquals(1, users.findByUsername("mira").orElseThrow().getTokenVersion());

        assertEquals("hashed:new-password", users.findByUsername("mira").orElseThrow().getPasswordHash());
        assertEquals(1, published.size());
        PasswordChanged event = assertInstanceOf(PasswordChanged.class, published.getFirst());
        assertEquals(5L, event.userId());
        assertEquals("identity.password-changed", event.eventName());
        assertEquals(Map.of("userId", 5L, "username", "mira"), event.payload());
    }

    @Test
    void aWrongCurrentPasswordChangesNothing() {
        BusinessRuleException e = assertThrows(BusinessRuleException.class,
                () -> change.handle(new ChangeOwnPasswordCommand("mira", "guess", "new-password")));

        assertEquals("Current password is incorrect", e.getMessage());
        assertEquals("hashed:old-password", users.findByUsername("mira").orElseThrow().getPasswordHash());
        assertEquals(0, users.findByUsername("mira").orElseThrow().getTokenVersion(), "sessions stay open");
        assertTrue(published.isEmpty());
    }

    @Test
    void theNewPasswordMustDifferFromTheCurrentOne() {
        BusinessRuleException e = assertThrows(BusinessRuleException.class,
                () -> change.handle(new ChangeOwnPasswordCommand("mira", "old-password", "old-password")));

        assertEquals("New password must be different from the current one", e.getMessage());
        assertTrue(published.isEmpty());
    }

    @Test
    void anUnknownUserIsNotFound() {
        assertThrows(NotFoundException.class, () -> change.handle(new ChangeOwnPasswordCommand("ghost", "old-password", "new-password")));
    }

    private static final class InMemoryUsers implements UserAccountRepository {
        private final Map<String, UserAccount> byUsername = new HashMap<>();

        @Override
        public Optional<UserAccount> findById(long id) {
            return byUsername.values().stream().filter(u -> u.getId() == id).findFirst();
        }

        @Override
        public Optional<UserAccount> findByUsername(String username) {
            return Optional.ofNullable(byUsername.get(username));
        }

        @Override
        public boolean existsByUsername(String username) {
            return byUsername.containsKey(username);
        }

        @Override
        public List<UserAccount> findAll() {
            return List.copyOf(byUsername.values());
        }

        @Override
        public long count() {
            return byUsername.size();
        }

        @Override
        public UserAccount save(UserAccount user) {
            byUsername.put(user.getUsername(), user);
            return user;
        }
    }
}
