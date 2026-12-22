package io.github.mcbelith.mcpass.bukkit.listeners;

import io.github.mcbelith.mcpass.bukkit.util.PassHeadItem;
import io.github.mcbelith.mcpass.bukkit.util.Replies;
import io.github.mcbelith.mcpass.common.MCPassProvider;
import io.github.mcengine.mclibs.api.account.Account;
import io.github.mcengine.mclibs.api.account.AccountTypes;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.plugin.Plugin;

import java.util.Optional;

/**
 * Activates a pass for the player who right-clicks its head.
 */
public final class MCPassListener implements Listener {

    private final Plugin plugin;
    private final MCPassProvider passes;
    private final Replies replies;

    /**
     * Creates the listener.
     * @param plugin The MCPass plugin.
     * @param passes The pass storage facade.
     * @param replies Sends answers from any thread.
     */
    public MCPassListener(Plugin plugin, MCPassProvider passes, Replies replies) {
        this.plugin = plugin;
        this.passes = passes;
        this.replies = replies;
    }

    /**
     * Activates the pass of the head in the main hand.
     * @param event The interaction.
     */
    @EventHandler(ignoreCancelled = true)
    public void onInteract(PlayerInteractEvent event) {
        Action action = event.getAction();
        if (event.getHand() != EquipmentSlot.HAND
                || action != Action.RIGHT_CLICK_AIR && action != Action.RIGHT_CLICK_BLOCK) {
            return;
        }
        Optional<String> passId = PassHeadItem.readPassId(plugin, event.getItem());
        if (passId.isEmpty()) {
            return;
        }
        event.setCancelled(true); // do not place the head

        Player player = event.getPlayer();
        if (!AccountTypes.PLAYER.equalsIgnoreCase(PassHeadItem.readAccountType(plugin, event.getItem()))) {
            player.sendMessage("§cThis pass item is bound to an unsupported account type.");
            return;
        }
        passes.setActivePass(Account.player(player.getUniqueId()), passId.get())
            .thenRun(() -> replies.send(player, "§aActivated pass §f" + passId.get().toLowerCase() + "§a for you."))
            .exceptionally(ex -> {
                replies.send(player, "§cCould not activate that pass. Please try again.");
                return null;
            });
    }
}
