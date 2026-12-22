package io.github.mcbelith.mcpass.bukkit.economy;

import io.github.mcengine.mclibs.api.account.Account;
import io.github.mcbelith.mcpass.common.level.PassEconomy;
import org.bukkit.plugin.Plugin;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.function.Supplier;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Binds {@link PassEconomy} to the running MCEconomy plugin.
 *
 * <p>Every MCEconomy type is resolved through the MCEconomy plugin's own
 * classloader, so MCPass compiles with no MCEconomy artifact (its packages live in
 * another organization's registry). MCPass and MCEconomy key wallets the same way,
 * {@code (account_type, account_uuid)}, so a pass account pays from the matching
 * MCEconomy wallet. Failures degrade rather than throw: an unbound or disabled
 * MCEconomy reads as unavailable, and a failed call fails only that payment.</p>
 */
public final class MCEconomyBridge implements PassEconomy {

    /**
     * The MCEconomy plugin name, as declared in its {@code plugin.yml}.
     */
    public static final String PLUGIN_NAME = "MCEconomy";

    private static final String PROVIDER_CLASS = "io.github.mcclauneck.mceconomy.common.MCEconomyProvider";
    private static final String CURRENCY_CLASS = "io.github.mcclauneck.mceconomy.api.models.Currency";
    private static final String LOG_SCOPE_CLASS = "io.github.mcclauneck.mceconomy.api.models.LogScope";

    private final Logger logger;
    private final Plugin host;
    private final Method getProvider;
    private final Method getCurrency;
    private final Method removeBalance;
    private final Object spendScope;

    /**
     * Whether a call failure has been logged, so a lasting problem is logged once.
     */
    private volatile boolean failureLogged;

    private MCEconomyBridge(Logger logger, Plugin host, Method getProvider, Method getCurrency,
                            Method removeBalance, Object spendScope) {
        this.logger = logger;
        this.host = host;
        this.getProvider = getProvider;
        this.getCurrency = getCurrency;
        this.removeBalance = removeBalance;
        this.spendScope = spendScope;
    }

    /**
     * Supplies the economy for level purchases, binding to MCEconomy the first
     * time it is found enabled, and {@link PassEconomy#NONE} until then.
     * @param plugin This plugin, for the plugin manager and logger.
     * @return The economy supplier.
     */
    public static Supplier<PassEconomy> supplier(Plugin plugin) {
        return new Supplier<>() {
            private volatile PassEconomy bound;
            private volatile boolean refused;

            @Override
            public PassEconomy get() {
                PassEconomy current = bound;
                if (current != null) {
                    return current;
                }
                Plugin host = plugin.getServer().getPluginManager().getPlugin(PLUGIN_NAME);
                if (host == null || !host.isEnabled() || refused) {
                    return PassEconomy.NONE;
                }
                synchronized (this) {
                    if (bound == null && !refused) {
                        MCEconomyBridge resolved = resolve(plugin.getLogger(), host);
                        if (resolved == null) {
                            refused = true;
                        } else {
                            bound = resolved;
                        }
                    }
                }
                return bound != null ? bound : PassEconomy.NONE;
            }
        };
    }

    /**
     * Resolves the handles against the loaded MCEconomy plugin.
     * @param logger The logger for a failed bind.
     * @param host The MCEconomy plugin.
     * @return The bridge, or null when MCEconomy does not expose the expected API.
     */
    static MCEconomyBridge resolve(Logger logger, Plugin host) {
        try {
            ClassLoader loader = host.getClass().getClassLoader();
            Class<?> providerClass = Class.forName(PROVIDER_CLASS, false, loader);
            Class<?> currencyClass = Class.forName(CURRENCY_CLASS, false, loader);
            Class<?> logScopeClass = Class.forName(LOG_SCOPE_CLASS, false, loader);

            // Declared on MCEconomy's abstract plugin base, inherited by its platform entry points.
            Method getProvider = host.getClass().getMethod("getProvider");
            Method getCurrency = providerClass.getMethod("getCurrency", String.class);
            Method removeBalance = providerClass.getMethod("removeBalance", String.class, UUID.class, currencyClass,
                long.class, logScopeClass, UUID.class, String.class, String.class);
            Object spend = logScopeClass.getMethod("valueOf", String.class).invoke(null, "SPEND");
            logger.info("Pass levels are paid through MCEconomy");
            return new MCEconomyBridge(logger, host, getProvider, getCurrency, removeBalance, spend);
        } catch (ReflectiveOperationException | RuntimeException e) {
            logger.severe("Could not bind to MCEconomy (" + e.getClass().getSimpleName() + ": " + e.getMessage()
                + "). The installed MCEconomy version may be incompatible; pass levels cannot be bought.");
            return null;
        }
    }

    /** {@inheritDoc} */
    @Override
    public boolean isAvailable() {
        return provider() != null;
    }

    /** {@inheritDoc} */
    @Override
    public boolean hasCurrency(String code) {
        return currency(code) != null;
    }

    /** {@inheritDoc} */
    @Override
    public CompletableFuture<Void> withdraw(Account account, String currency, long amount,
                                            String referenceType, String referenceId) {
        Object provider = provider();
        Object handle = currency(currency);
        if (provider == null || handle == null) {
            return CompletableFuture.failedFuture(new IllegalStateException("MCEconomy cannot take the payment"));
        }
        try {
            Object result = removeBalance.invoke(provider, account.type(), account.uuid(), handle, amount,
                spendScope, UUID.randomUUID(), referenceType, referenceId);
            if (result instanceof CompletableFuture<?> future) {
                return future.thenAccept(ignored -> { });
            }
            return CompletableFuture.failedFuture(new IllegalStateException("MCEconomy returned an unexpected result"));
        } catch (InvocationTargetException e) {
            return CompletableFuture.failedFuture(e.getCause() == null ? e : e.getCause());
        } catch (ReflectiveOperationException | RuntimeException e) {
            logOnce(e);
            return CompletableFuture.failedFuture(e);
        }
    }

    /**
     * Reads MCEconomy's cached currency for a code.
     * @param code The currency system code.
     * @return The host currency object, or null.
     */
    private Object currency(String code) {
        Object provider = provider();
        if (provider == null || code == null || code.isBlank()) {
            return null;
        }
        try {
            return getCurrency.invoke(provider, code);
        } catch (ReflectiveOperationException | RuntimeException e) {
            logOnce(e);
            return null;
        }
    }

    /**
     * Reads the live MCEconomy provider.
     * @return The provider, or null when MCEconomy is disabled or still starting.
     */
    private Object provider() {
        if (!host.isEnabled()) {
            return null;
        }
        try {
            return getProvider.invoke(host);
        } catch (ReflectiveOperationException | RuntimeException e) {
            logOnce(e);
            return null;
        }
    }

    /**
     * Logs the first call failure and stays quiet afterwards.
     * @param error The failure.
     */
    private void logOnce(Throwable error) {
        if (!failureLogged) {
            failureLogged = true;
            logger.log(Level.WARNING, "A call into MCEconomy failed; pass levels cannot be bought until this is "
                + "resolved. This message is logged once.", error);
        }
    }
}
