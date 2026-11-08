package io.github.mcbelith.mcpass.bukkit.identity;

import io.github.mcbelith.mcpass.common.account.AccountResolver;
import org.bukkit.plugin.Plugin;

import java.util.Optional;

/**
 * Chooses, once at enable time, which account owns a player's passes.
 *
 * <ul>
 *   <li>MCIdentity not installed: the player account.</li>
 *   <li>MCIdentity installed and bound: the active identity.</li>
 *   <li>MCIdentity installed but unreadable: no account, so passes stay off
 *       instead of new player passes hiding the identities' existing ones.</li>
 * </ul>
 *
 * @param resolver The account resolver every pass feature uses.
 * @param identity The MCIdentity bridge, present only when MCIdentity is bound.
 */
public record AccountBinding(AccountResolver resolver, Optional<MCIdentityBridge> identity) {

    /**
     * The problem players see while MCIdentity is installed but unreadable.
     */
    static final String IDENTITY_UNREADABLE =
        "Passes are unavailable: MCIdentity is installed but MCPass could not read it.";

    /**
     * Binds the resolver for the running server.
     * @param plugin The MCPass plugin.
     * @return The binding.
     */
    public static AccountBinding bind(Plugin plugin) {
        if (plugin.getServer().getPluginManager().getPlugin(MCIdentityBridge.PLUGIN_NAME) == null) {
            plugin.getLogger().info(MCIdentityBridge.PLUGIN_NAME
                + " is not installed; passes belong to players.");
            return new AccountBinding(AccountResolver.players(), Optional.empty());
        }
        Optional<MCIdentityBridge> bridge = MCIdentityBridge.resolve(plugin);
        if (bridge.isEmpty()) {
            plugin.getLogger().warning(MCIdentityBridge.PLUGIN_NAME
                + " is installed but could not be read; pass features stay off until it can be.");
            return new AccountBinding(AccountResolver.unavailable(IDENTITY_UNREADABLE), Optional.empty());
        }
        plugin.getLogger().info("Found " + MCIdentityBridge.PLUGIN_NAME + "; passes belong to active identities.");
        return new AccountBinding(AccountResolver.identities(bridge.get()), bridge);
    }
}
