package io.github.mcbelith.mcpass.common.account;

import io.github.mcbelith.mcpass.api.model.Account;
import io.github.mcbelith.mcpass.api.model.AccountTypes;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

class AccountResolverTest {

    private static IdentitySource source(boolean ready, UUID identity) {
        return new IdentitySource() {
            @Override
            public boolean isReady() {
                return ready;
            }

            @Override
            public Optional<UUID> activeIdentityUuid(UUID playerUuid) {
                return Optional.ofNullable(identity);
            }
        };
    }

    @Test
    @DisplayName("Without MCIdentity a player owns their passes")
    void playersOwnTheirPasses() {
        UUID player = UUID.randomUUID();
        AccountResolver resolver = AccountResolver.players();
        assertEquals(Account.player(player), resolver.lookup(player).account());
        assertEquals(AccountTypes.PLAYER, resolver.type());
    }

    @Test
    @DisplayName("With MCIdentity the equipped identity owns the passes")
    void identitiesOwnThePasses() {
        UUID identity = UUID.randomUUID();
        AccountResolver resolver = AccountResolver.identities(source(true, identity));
        assertEquals(Account.identity(identity), resolver.lookup(UUID.randomUUID()).account());
        assertEquals(AccountTypes.IDENTITY, resolver.type());
    }

    @Test
    @DisplayName("No equipped identity, or MCIdentity still starting, gives no account")
    void identityProblems() {
        UUID player = UUID.randomUUID();
        assertEquals(AccountResolver.NO_ACTIVE_IDENTITY,
            AccountResolver.identities(source(true, null)).lookup(player).problem());
        AccountLookup starting = AccountResolver.identities(source(false, UUID.randomUUID())).lookup(player);
        assertEquals(AccountResolver.IDENTITY_NOT_READY, starting.problem());
        assertNull(starting.account());
    }

    @Test
    @DisplayName("An unreadable MCIdentity gives nobody an account")
    void unavailable() {
        AccountLookup lookup = AccountResolver.unavailable("broken").lookup(UUID.randomUUID());
        assertEquals("broken", lookup.problem());
        assertEquals(Optional.empty(), lookup.asOptional());
    }

    @Test
    @DisplayName("Account types must be lower-case snake_case")
    void accountTypeRule() {
        UUID uuid = UUID.randomUUID();
        assertEquals("clan", new Account("clan", uuid).type());
        assertThrows(IllegalArgumentException.class, () -> new Account("Clan", uuid));
        assertThrows(IllegalArgumentException.class, () -> new Account("1clan", uuid));
        assertThrows(IllegalArgumentException.class, () -> new Account("x".repeat(51), uuid));
    }
}
