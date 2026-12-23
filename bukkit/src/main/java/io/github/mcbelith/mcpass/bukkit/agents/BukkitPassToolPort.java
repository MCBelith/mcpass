package io.github.mcbelith.mcpass.bukkit.agents;

import io.github.mcbelith.mcpass.api.model.MCPass;
import io.github.mcbelith.mcpass.api.model.MCPassDefinition;
import io.github.mcbelith.mcpass.common.MCPassProvider;
import io.github.mcbelith.mcpass.tools.PassToolPort;
import io.github.mcengine.mclibs.api.account.Account;
import org.bukkit.plugin.Plugin;

import java.util.Collection;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/**
 * Gives the AI tools read access to the online players and their passes.
 *
 * @param plugin The MCPass plugin.
 * @param storage The pass storage facade.
 */
public record BukkitPassToolPort(Plugin plugin, MCPassProvider storage) implements PassToolPort {

    @Override
    public boolean isOnlinePlayer(UUID playerUuid) {
        return plugin.isEnabled() && plugin.getServer().getPlayer(playerUuid) != null;
    }

    @Override
    public CompletableFuture<Collection<MCPass>> passes(Account account) {
        return storage.getPasses(account);
    }

    @Override
    public CompletableFuture<Optional<MCPass>> activePass(Account account) {
        return storage.getActivePass(account);
    }

    @Override
    public CompletableFuture<Collection<MCPassDefinition>> definitions() {
        return storage.getPassDefinitions();
    }
}
