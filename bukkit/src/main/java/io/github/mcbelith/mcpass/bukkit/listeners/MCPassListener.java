package io.github.mcbelith.mcpass.bukkit.listeners;

import io.github.mcbelith.mcpass.bukkit.scheduler.Schedulers;
import io.github.mcbelith.mcpass.bukkit.util.PassHeadItem;
import io.github.mcbelith.mcpass.common.MCPassManager;
import io.github.mcbelith.mcpass.common.MCPassProvider;
import io.github.mcoriax.mcidentity.bukkit.event.MCIdentityEquipEvent;
import io.github.mcoriax.mcidentity.bukkit.event.MCIdentityUnequipEvent;
import io.github.mcoriax.mcidentity.common.MCIdentityProvider;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.plugin.Plugin;

import java.util.Optional;
import java.util.UUID;

/**
 * Core gameplay listener.
 *
 * <p>Two responsibilities:</p>
 * <ol>
 *   <li><strong>Activation.</strong> Right-clicking a pass {@code PLAYER_HEAD}
 *   activates that pass for the player's <em>active identity</em>. Activation
 *   deactivates every other pass the identity owns, so only one pass is ever
 *   active.</li>
 *   <li><strong>Identity sync.</strong> When a player equips or unequips an
 *   identity through MCIdentity, the RAM active-pass cache is refreshed so pass
 *   data always follows the active identity, never the base player UUID.</li>
 * </ol>
 */
public class MCPassListener implements Listener {

    /**
     * The owning plugin, used for the pass head PDC namespace and scheduling.
     */
    private final Plugin plugin;

    /**
     * Creates the listener.
     * @param plugin The owning plugin.
     */
    public MCPassListener(Plugin plugin) {
        this.plugin = plugin;
    }

    /**
     * Activates a pass when a player right-clicks its Player Head. The pass is
     * bound to the player's active identity UUID resolved through MCIdentity —
     * never the player's base UUID.
     * @param event The interaction event.
     */
    @EventHandler(priority = EventPriority.NORMAL, ignoreCancelled = true)
    public void onInteract(PlayerInteractEvent event) {
        if (event.getHand() != EquipmentSlot.HAND) {
            return; // handle the main hand only, never the off-hand copy
        }
        Action action = event.getAction();
        if (action != Action.RIGHT_CLICK_AIR && action != Action.RIGHT_CLICK_BLOCK) {
            return;
        }
        Optional<String> optPassId = PassHeadItem.readPassId(plugin, event.getItem());
        if (optPassId.isEmpty()) {
            return;
        }
        event.setCancelled(true); // consume the interaction; do not place the head

        Player player = event.getPlayer();
        String passId = optPassId.get();
        String accountType = PassHeadItem.readAccountType(plugin, event.getItem());

        // Only identity-bound pass items are activated for now; other account
        // types (world, guild, clan…) are reserved for later and held here.
        if (!PassHeadItem.ACCOUNT_TYPE_IDENTITY.equalsIgnoreCase(accountType)) {
            player.sendMessage("§cThis pass item is bound to an unsupported account type.");
            return;
        }

        if (!MCPassProvider.hasDatabase()) {
            player.sendMessage("§cThe pass system is still starting up. Try again shortly.");
            return;
        }
        if (!MCIdentityProvider.hasDatabase()) {
            player.sendMessage("§cMCIdentity is not ready yet. Try again shortly.");
            return;
        }

        UUID playerUuid = player.getUniqueId();
        MCIdentityProvider.instance.getActiveIdentity(playerUuid).thenAccept(optIdentity -> {
            if (optIdentity.isEmpty()) {
                // No identity is a full stop: passes are never bound to the base
                // player UUID, so hold activation until an identity is equipped.
                message(player, "§cYou need an active identity before activating a pass.");
                return;
            }
            UUID identityUuid = optIdentity.get();
            MCPassProvider.instance.setActivePass(identityUuid, passId)
                .thenRun(() -> message(player, "§aActivated pass §f" + passId.toLowerCase() + "§a for your active identity."))
                .exceptionally(ex -> {
                    message(player, "§cCould not activate that pass. Please try again.");
                    return null;
                });
        });
    }

    /**
     * When an identity is equipped, load its active pass into the RAM cache so
     * hot-path lookups resolve without a database round trip.
     * @param event The equip event.
     */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onIdentityEquip(MCIdentityEquipEvent event) {
        if (!MCPassProvider.hasDatabase()) {
            return;
        }
        UUID identityUuid = event.getIdentityUuid();
        MCPassProvider.instance.getActivePass(identityUuid).thenAccept(optActive ->
            MCPassManager.cacheActivePass(identityUuid, optActive.map(p -> p.getMcpassId()).orElse(null)));
    }

    /**
     * When an identity is unequipped, drop its cached active pass; pass data is
     * reloaded the next time the identity is equipped.
     * @param event The unequip event.
     */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onIdentityUnequip(MCIdentityUnequipEvent event) {
        MCPassManager.cacheActivePass(event.getIdentityUuid(), null);
    }

    /**
     * Sends a message to a player on the thread that owns them, so the call is
     * correct on Folia as well as Spigot and Paper.
     * @param player The recipient.
     * @param text The message.
     */
    private void message(Player player, String text) {
        Schedulers.runForEntity(player, () -> {
            if (player.isOnline()) {
                player.sendMessage(text);
            }
        });
    }
}
