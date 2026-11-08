package io.github.mcbelith.mcpass.bukkit.agents;

import io.github.mcbelith.mcpass.api.model.Account;
import io.github.mcbelith.mcpass.api.model.MCPass;
import io.github.mcbelith.mcpass.api.model.MCPassDefinition;
import io.github.mcbelith.mcpass.common.MCPassProvider;
import io.github.mcbelith.mcpass.common.account.AccountLookup;
import io.github.mcbelith.mcpass.common.account.AccountResolver;
import io.github.mcbelith.mcpass.tools.PassToolPort;
import org.bukkit.plugin.Plugin;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/**
 * Gives the AI tools read access to the running server: who is online, which
 * account owns a player's passes, and the passes themselves.
 */
public final class BukkitPassToolPort implements PassToolPort {

    /**
     * The problem reported while pass storage is not up yet.
     */
    static final String NOT_READY = "The pass system is still starting up. Try again shortly.";

    /**
     * The MCPass plugin.
     */
    private final Plugin plugin;

    /**
     * Turns a player into the account that owns their passes.
     */
    private final AccountResolver accounts;

    /**
     * Creates the port.
     * @param plugin The MCPass plugin.
     * @param accounts The account resolver every pass feature uses.
     */
    public BukkitPassToolPort(Plugin plugin, AccountResolver accounts) {
        this.plugin = plugin;
        this.accounts = accounts;
    }

    @Override
    public CompletableFuture<Boolean> isOnlinePlayer(UUID playerUuid) {
        return CompletableFuture.completedFuture(playerUuid != null && plugin.isEnabled()
            && plugin.getServer().getPlayer(playerUuid) != null);
    }

    @Override
    public CompletableFuture<AccountAnswer> playerAccount(UUID playerUuid) {
        if (!MCPassProvider.hasDatabase()) {
            return CompletableFuture.completedFuture(new AccountAnswer(null, NOT_READY));
        }
        AccountLookup lookup = accounts.lookup(playerUuid);
        return CompletableFuture.completedFuture(new AccountAnswer(lookup.account(), lookup.problem()));
    }

    @Override
    public CompletableFuture<Collection<MCPass>> passes(Account account) {
        return MCPassProvider.hasDatabase() ? MCPassProvider.instance.getPasses(account)
            : CompletableFuture.completedFuture(List.of());
    }

    @Override
    public CompletableFuture<Optional<MCPass>> activePass(Account account) {
        return MCPassProvider.hasDatabase() ? MCPassProvider.instance.getActivePass(account)
            : CompletableFuture.completedFuture(Optional.empty());
    }

    @Override
    public CompletableFuture<Collection<MCPassDefinition>> definitions() {
        return MCPassProvider.hasDatabase() ? MCPassProvider.instance.getPassDefinitions()
            : CompletableFuture.completedFuture(List.of());
    }
}
