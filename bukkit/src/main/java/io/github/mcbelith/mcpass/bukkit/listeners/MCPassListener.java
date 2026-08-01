package io.github.mcbelith.mcpass.bukkit.listeners;

import io.github.mcbelith.mcpass.bukkit.identity.ActiveIdentity;
import io.github.mcbelith.mcpass.bukkit.identity.MCIdentityBridge;
import io.github.mcbelith.mcpass.bukkit.scheduler.Schedulers;
import io.github.mcbelith.mcpass.bukkit.util.PassHeadItem;
import io.github.mcbelith.mcpass.common.MCPassManager;
import io.github.mcbelith.mcpass.common.MCPassProvider;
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
 *
 * <p>The identity sync handlers are not {@code @EventHandler} methods: MCPass
 * does not compile against MCIdentity, so its event types cannot appear in a
 * method signature here. {@link #onIdentityEquipped(UUID)} and
 * {@link #onIdentityUnequipped(UUID)} are subscribed reflectively instead, by
 * {@link MCIdentityBridge#subscribeIdentitySwaps}.</p>
 */
public class MCPassListener implements Listener {

    /**
     * The owning plugin, used for the pass head PDC namespace and scheduling.
     */
    private final Plugin plugin;

    /**
     * Resolves the acting player's active identity through MCIdentity.
     */
    private final MCIdentityBridge identity;

    /**
     * Creates the listener.
     * @param plugin The owning plugin.
     * @param identity The MCIdentity bridge.
     */
    public MCPassListener(Plugin plugin, MCIdentityBridge identity) {
        this.plugin = plugin;
        this.identity = identity;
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
        if (!identity.isReady()) {
            player.sendMessage("§cMCIdentity is not ready yet. Try again shortly.");
            return;
        }

        // The identity comes from MCIdentity's RAM session cache, so it resolves
        // synchronously here on the thread that owns the interacting player.
        Optional<ActiveIdentity> optIdentity = identity.activeIdentity(player.getUniqueId());
        if (optIdentity.isEmpty()) {
            // No identity is a full stop: passes are never bound to the base
            // player UUID, so hold activation until an identity is equipped.
            player.sendMessage("§cYou need an active identity before activating a pass.");
            return;
        }

        UUID identityUuid = optIdentity.get().identityUuid();
        MCPassProvider.instance.setActivePass(identityUuid, passId)
            .thenRun(() -> message(player, "§aActivated pass §f" + passId.toLowerCase() + "§a for your active identity."))
            .exceptionally(ex -> {
                message(player, "§cCould not activate that pass. Please try again.");
                return null;
            });
    }

    /**
     * When an identity is equipped, load its active pass into the RAM cache so
     * hot-path lookups resolve without a database round trip.
     *
     * <p>Subscribed reflectively through
     * {@link MCIdentityBridge#subscribeIdentitySwaps}, not by annotation.</p>
     * @param identityUuid The identity that was equipped.
     */
    public void onIdentityEquipped(UUID identityUuid) {
        if (!MCPassProvider.hasDatabase()) {
            return;
        }
        MCPassProvider.instance.getActivePass(identityUuid).thenAccept(optActive ->
            MCPassManager.cacheActivePass(identityUuid, optActive.map(p -> p.getMcpassId()).orElse(null)));
    }

    /**
     * When an identity is unequipped, drop its cached active pass; pass data is
     * reloaded the next time the identity is equipped.
     *
     * <p>Subscribed reflectively through
     * {@link MCIdentityBridge#subscribeIdentitySwaps}, not by annotation.</p>
     * @param identityUuid The identity that was unequipped.
     */
    public void onIdentityUnequipped(UUID identityUuid) {
        MCPassManager.cacheActivePass(identityUuid, null);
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
