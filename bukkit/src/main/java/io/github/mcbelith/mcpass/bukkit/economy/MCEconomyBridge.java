package io.github.mcbelith.mcpass.bukkit.economy;

import io.github.mcbelith.mcpass.common.level.PassEconomy;
import io.github.mcclauneck.mceconomy.api.models.Currency;
import io.github.mcclauneck.mceconomy.api.models.LogScope;
import io.github.mcclauneck.mceconomy.common.MCEconomyProvider;
import io.github.mcengine.mclibs.api.account.Account;
import org.bukkit.plugin.Plugin;

import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Takes pass level payments through the MCEconomy provider that the running
 * MCEconomy registers with the server.
 *
 * <p>MCEconomy is optional: its classes are only touched after its plugin is
 * found enabled, and without it every payment is refused. Both plugins key an
 * account the same way, so a pass account pays from its own wallet.</p>
 */
public final class MCEconomyBridge implements PassEconomy {

    private static final String PLUGIN_NAME = "MCEconomy";

    private final Plugin plugin;
    private final AtomicBoolean problemLogged = new AtomicBoolean();

    /**
     * Creates the bridge.
     * @param plugin The MCPass plugin.
     */
    public MCEconomyBridge(Plugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean isAvailable() {
        return provider() != null;
    }

    @Override
    public boolean hasCurrency(String code) {
        MCEconomyProvider provider = provider();
        return provider != null && provider.getCurrency(code) != null;
    }

    @Override
    public CompletableFuture<Void> withdraw(Account account, String currency, long amount,
                                            String referenceType, String referenceId) {
        try {
            MCEconomyProvider provider = provider();
            Currency handle = provider == null ? null : provider.getCurrency(currency);
            if (handle == null) {
                return CompletableFuture.failedFuture(new IllegalStateException("MCEconomy cannot take the payment"));
            }
            return provider.removeBalance(account.type(), account.uuid(), handle, amount, LogScope.SPEND,
                UUID.randomUUID(), referenceType, referenceId).thenAccept(balance -> { });
        } catch (RuntimeException | LinkageError e) {
            // The caller gives the level back only when the future fails.
            return CompletableFuture.failedFuture(e);
        }
    }

    @Override
    public CompletableFuture<Void> deposit(Account account, String currency, long amount,
                                           String referenceType, String referenceId) {
        try {
            MCEconomyProvider provider = provider();
            Currency handle = provider == null ? null : provider.getCurrency(currency);
            if (handle == null) {
                return CompletableFuture.failedFuture(new IllegalStateException("MCEconomy cannot give the payment back"));
            }
            return provider.addBalance(account.type(), account.uuid(), handle, amount, LogScope.RECEIVE,
                UUID.randomUUID(), referenceType, referenceId).thenAccept(balance -> { });
        } catch (RuntimeException | LinkageError e) {
            return CompletableFuture.failedFuture(e);
        }
    }

    /** Looked up on each use, so an MCEconomy that is enabled later is found. */
    private MCEconomyProvider provider() {
        Plugin economy = plugin.getServer().getPluginManager().getPlugin(PLUGIN_NAME);
        if (economy == null || !economy.isEnabled()) {
            return null;
        }
        try {
            MCEconomyProvider provider = plugin.getServer().getServicesManager().load(MCEconomyProvider.class);
            if (provider == null) {
                logOnce("it registers no provider");
            }
            return provider;
        } catch (LinkageError e) {
            logOnce(e.toString());
            return null;
        }
    }

    private void logOnce(String problem) {
        if (problemLogged.compareAndSet(false, true)) {
            plugin.getLogger().warning("Pass levels cannot be bought through this MCEconomy: " + problem
                + ". MCPass needs MCEconomy 3.0.0 or newer.");
        }
    }
}
