package io.github.mcbelith.mcpass.bukkit.listeners;

import io.github.mcbelith.mcpass.bukkit.util.PassHeadItem;
import io.github.mcbelith.mcpass.bukkit.util.Replies;
import io.github.mcbelith.mcpass.common.MCPassProvider;
import io.github.mcbelith.mcpass.common.PassEndedException;
import io.github.mcengine.mclibs.api.account.Account;
import io.github.mcengine.mclibs.api.account.AccountTypes;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.plugin.Plugin;

import java.util.Locale;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;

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
     * @param passes The MCPass API.
     * @param replies Sends answers from any thread.
     */
    public MCPassListener(Plugin plugin, MCPassProvider passes, Replies replies) {
        this.plugin = plugin;
        this.passes = passes;
        this.replies = replies;
    }

    /**
     * Activates the pass of the head in the main hand. Bukkit reports a click in
     * the air as cancelled, so a refusal is read from the item's own result.
     * @param event The interaction.
     */
    @EventHandler
    public void onInteract(PlayerInteractEvent event) {
        Action action = event.getAction();
        if (event.getHand() != EquipmentSlot.HAND || event.useItemInHand() == Event.Result.DENY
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
        if (!PassHeadItem.worksFor(plugin, event.getItem(), player.getUniqueId())) {
            player.sendMessage("§cThis pass head belongs to another player.");
            return;
        }
        replies.reportFailure(player, "§cCould not activate that pass. Please try again.",
            passes.setActivePass(Account.player(player.getUniqueId()), passId.get())
                .thenRun(() -> replies.send(player,
                    "§aActivated pass §f" + passId.get().toLowerCase(Locale.ROOT) + "§a for you."))
                .exceptionallyCompose(error -> {
                    if (error.getCause() instanceof PassEndedException) {
                        replies.send(player, "§cThat pass has ended. Your active pass stays as it is.");
                        return CompletableFuture.completedFuture(null);
                    }
                    return CompletableFuture.failedFuture(error);
                }));
    }
}
