package io.github.mcbelith.mcpass.common.account;

import io.github.mcbelith.mcpass.api.model.Account;
import io.github.mcbelith.mcpass.api.model.AccountTypes;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class AccountResolverTest {

    @Test
    @DisplayName("A player owns their passes through the player account")
    void playersOwnTheirPasses() {
        UUID player = UUID.randomUUID();
        AccountResolver resolver = AccountResolver.players();
        assertEquals(Account.player(player), resolver.lookup(player).account());
        assertEquals(AccountTypes.PLAYER, resolver.type());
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
