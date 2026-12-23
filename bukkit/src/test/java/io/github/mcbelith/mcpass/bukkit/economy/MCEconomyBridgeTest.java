package io.github.mcbelith.mcpass.bukkit.economy;

import io.github.mcclauneck.mceconomy.api.models.Currency;
import io.github.mcclauneck.mceconomy.api.models.LogScope;
import io.github.mcclauneck.mceconomy.common.MCEconomyProvider;
import io.github.mcengine.mclibs.api.account.Account;
import org.bukkit.Server;
import org.bukkit.plugin.Plugin;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Checks how the bridge finds MCEconomy and pays through it.
 */
class MCEconomyBridgeTest {

    private final Server server = mock(Server.class, RETURNS_DEEP_STUBS);
    private final Plugin host = mock(Plugin.class);
    private final MCEconomyProvider provider = mock(MCEconomyProvider.class);
    private final Currency star = new Currency(7, "star", "Star", true, Instant.EPOCH, Instant.EPOCH);
    private final Account account = Account.player(UUID.randomUUID());
    private MCEconomyBridge bridge;

    @BeforeEach
    void setUp() {
        Plugin plugin = mock(Plugin.class);
        when(plugin.getServer()).thenReturn(server);
        when(plugin.getLogger()).thenReturn(Logger.getAnonymousLogger());
        when(server.getPluginManager().getPlugin("MCEconomy")).thenReturn(host);
        when(server.getServicesManager().load(MCEconomyProvider.class)).thenReturn(provider);
        when(host.isEnabled()).thenReturn(true);
        when(provider.getCurrency("star")).thenReturn(star);
        bridge = new MCEconomyBridge(plugin);
    }

    @Test
    @DisplayName("A payment is removed from the account's wallet as spending")
    void paysFromTheWallet() {
        payment(CompletableFuture.completedFuture(5L));

        assertTrue(bridge.isAvailable());
        assertTrue(bridge.hasCurrency("star"));
        assertFalse(bridge.hasCurrency("moon"));
        bridge.withdraw(account, "star", 10L, "mcpass_level", "season1:1").join();
        verify(provider).removeBalance(eq("player"), eq(account.uuid()), eq(star), eq(10L), eq(LogScope.SPEND),
            any(), eq("mcpass_level"), eq("season1:1"));
    }

    @Test
    @DisplayName("A refused payment and an MCEconomy with other methods both fail the payment")
    void failedPayments() {
        payment(CompletableFuture.failedFuture(new IllegalStateException("Insufficient funds")));
        assertTrue(bridge.withdraw(account, "star", 10L, "t", "r").isCompletedExceptionally());

        when(provider.getCurrency("star")).thenThrow(new NoSuchMethodError("getCurrency"));
        assertTrue(bridge.withdraw(account, "star", 10L, "t", "r").isCompletedExceptionally());
    }

    @Test
    @DisplayName("Without a running MCEconomy 3 there is no economy")
    void unavailable() {
        when(server.getServicesManager().load(MCEconomyProvider.class)).thenReturn(null);
        assertFalse(bridge.isAvailable());

        when(server.getPluginManager().getPlugin("MCEconomy")).thenReturn(null);
        assertFalse(bridge.isAvailable());
        assertFalse(bridge.hasCurrency("star"));
        assertTrue(bridge.withdraw(account, "star", 10L, "t", "r").isCompletedExceptionally());
    }

    private void payment(CompletableFuture<Long> result) {
        when(provider.removeBalance(any(), any(), any(), anyLong(), any(), any(),
            any(), any())).thenReturn(result);
    }
}
