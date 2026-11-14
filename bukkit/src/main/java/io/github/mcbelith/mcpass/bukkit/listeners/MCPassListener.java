package io.github.mcbelith.mcpass.bukkit.listeners;

import io.github.mcbelith.mcpass.api.model.Account;
import io.github.mcbelith.mcpass.api.model.AccountTypes;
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
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.plugin.Plugin;

import java.util.Optional;

/**
 * Core gameplay listener.
 *
 * <p>Two responsibilities:</p>
 * <ol>
 *   <li><strong>Activation.</strong> Right-clicking a pass {@code PLAYER_HEAD}
 *   activates that pass for the player's own {@code player} account.
 *   Activation deactivates every other pass the account owns, so only one pass
 *   is ever active.</li>
 *   <li><strong>Cache warm up.</strong> When a player joins, their active pass is
 *   loaded into the RAM cache; when they quit, it is dropped.</li>
 * </ol>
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
     * bound to the player's own {@code player} account.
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

        // A head tagged player activates for the clicking player's own pass
        // account; other account types (world, guild, clan…) are reserved for
        // later and held here.
        if (!AccountTypes.PLAYER.equalsIgnoreCase(accountType)) {
            player.sendMessage("§cThis pass item is bound to an unsupported account type.");
            return;
        }

        if (!MCPassProvider.hasDatabase()) {
            player.sendMessage("§cThe pass system is still starting up. Try again shortly.");
            return;
        }
        // Resolved synchronously on the thread that owns the interacting player.
        AccountLookup lookup = accounts.lookup(player.getUniqueId());
        if (lookup.account() == null) {
            player.sendMessage("§c" + lookup.problem());
            return;
        }

        Account account = lookup.account();
        MCPassProvider.instance.setActivePass(account, passId)
            .thenRun(() -> message(player, "§aActivated pass §f" + passId.toLowerCase() + "§a for you."))
            .exceptionally(ex -> {
                message(player, "§cCould not activate that pass. Please try again.");
                return null;
            });
    }

    /**
     * When a player joins, load their active pass into the RAM cache so hot-path
     * lookups resolve without a database round trip.
     * @param event The join event.
     */
    @EventHandler(priority = EventPriority.MONITOR)
    public void onJoin(PlayerJoinEvent event) {
        if (!MCPassProvider.hasDatabase()) {
            return;
        }
        Account account = accounts.lookup(event.getPlayer().getUniqueId()).account();
        if (account == null) {
            return;
        }
        MCPassProvider.instance.getActivePass(account).thenAccept(optActive ->
            MCPassManager.cacheActivePass(account, optActive.map(p -> p.getMcpassId()).orElse(null)));
    }

    /**
     * When a player quits, drop their cached active pass; it is reloaded the
     * next time they join.
     * @param event The quit event.
     */
    @EventHandler(priority = EventPriority.MONITOR)
    public void onQuit(PlayerQuitEvent event) {
        Account account = accounts.lookup(event.getPlayer().getUniqueId()).account();
        if (account != null) {
            MCPassManager.cacheActivePass(account, null);
        }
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
