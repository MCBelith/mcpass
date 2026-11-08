package io.github.mcbelith.mcpass.bukkit.listeners;

import io.github.mcbelith.mcpass.api.model.Account;
import io.github.mcbelith.mcpass.api.model.AccountTypes;
import io.github.mcbelith.mcpass.bukkit.identity.MCIdentityBridge;
import io.github.mcbelith.mcpass.bukkit.scheduler.Schedulers;
import io.github.mcbelith.mcpass.bukkit.util.PassHeadItem;
import io.github.mcbelith.mcpass.common.MCPassManager;
import io.github.mcbelith.mcpass.common.MCPassProvider;
import io.github.mcbelith.mcpass.common.account.AccountLookup;
import io.github.mcbelith.mcpass.common.account.AccountResolver;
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
 *   activates that pass for the player's pass account — their <em>active
 *   identity</em> with MCIdentity, the player without it. Activation deactivates
 *   every other pass the account owns, so only one pass is ever active.</li>
 *   <li><strong>Identity sync.</strong> When MCIdentity is bound and a player
 *   equips or unequips an identity, the RAM active-pass cache is refreshed so
 *   pass data follows the active identity.</li>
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
     * Turns the acting player into the account that owns their passes.
     */
    private final AccountResolver accounts;

    /**
     * Creates the listener.
     * @param plugin The owning plugin.
     * @param accounts The account resolver.
     */
    public MCPassListener(Plugin plugin, AccountResolver accounts) {
        this.plugin = plugin;
        this.accounts = accounts;
    }

    /**
     * Activates a pass when a player right-clicks its Player Head. The pass is
     * bound to the player's pass account: their active identity when MCIdentity
     * is bound, the player otherwise.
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

        // A head tagged identity or player activates for the clicking player's
        // own pass account; other account types (world, guild, clan…) are
        // reserved for later and held here.
        if (!AccountTypes.IDENTITY.equalsIgnoreCase(accountType) && !AccountTypes.PLAYER.equalsIgnoreCase(accountType)) {
            player.sendMessage("§cThis pass item is bound to an unsupported account type.");
            return;
        }

        if (!MCPassProvider.hasDatabase()) {
            player.sendMessage("§cThe pass system is still starting up. Try again shortly.");
            return;
        }
        // Resolved synchronously (MCIdentity answers from its RAM session cache)
        // on the thread that owns the interacting player. With MCIdentity bound,
        // a player with no identity equipped has no pass account yet.
        AccountLookup lookup = accounts.lookup(player.getUniqueId());
        if (lookup.account() == null) {
            player.sendMessage("§c" + lookup.problem());
            return;
        }

        Account account = lookup.account();
        String owner = AccountTypes.IDENTITY.equals(account.type()) ? "your active identity" : "you";
        MCPassProvider.instance.setActivePass(account, passId)
            .thenRun(() -> message(player, "§aActivated pass §f" + passId.toLowerCase() + "§a for " + owner + "."))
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
        Account account = Account.identity(identityUuid);
        MCPassProvider.instance.getActivePass(account).thenAccept(optActive ->
            MCPassManager.cacheActivePass(account, optActive.map(p -> p.getMcpassId()).orElse(null)));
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
        MCPassManager.cacheActivePass(Account.identity(identityUuid), null);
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
