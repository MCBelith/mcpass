package io.github.mcbelith.mcpass.bukkit.listeners;

import io.github.mcbelith.mcpass.bukkit.util.PassHeadItem;
import io.github.mcbelith.mcpass.bukkit.util.Replies;
import io.github.mcbelith.mcpass.common.MCPassProvider;
import io.github.mcbelith.mcpass.common.PassEndedException;
import io.github.mcengine.mclibs.api.account.Account;
import io.github.mcengine.mclibs.api.account.AccountTypes;
import io.github.mcengine.mclibs.bukkit.scheduler.PlatformScheduler;
import io.github.mcengine.mclibs.common.log.LogDraft;
import io.github.mcengine.mclibs.common.log.PluginLog;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.Plugin;

import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Activates a pass for the player who right-clicks its head.
 */
public final class MCPassListener implements Listener {

    private final Plugin plugin;
    private final MCPassProvider passes;
    private final Replies replies;
    private final PlatformScheduler scheduler;
    private final PluginLog log;

    /** Players whose key is being claimed, so that a second click waits. */
    private final Set<UUID> claiming = ConcurrentHashMap.newKeySet();

    /**
     * Creates the listener.
     * @param plugin The MCPass plugin.
     * @param passes The MCPass API.
     * @param replies Sends answers from any thread.
     * @param scheduler Gives a key back on the player's thread.
     * @param log Where every used key is written.
     */
    public MCPassListener(Plugin plugin, MCPassProvider passes, Replies replies, PlatformScheduler scheduler,
                          PluginLog log) {
        this.plugin = plugin;
        this.passes = passes;
        this.replies = replies;
        this.scheduler = scheduler;
        this.log = log;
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
        String id = passId.get().toLowerCase(Locale.ROOT);
        if (PassHeadItem.isKey(plugin, event.getItem())) {
            claim(player, event.getItem(), id);
        } else {
            report(player, activate(player, id));
        }
    }

    /**
     * Takes one key before the pass is given, so that a key is never used twice. It comes back when the player already
     * owns the pass, which keeps it free to trade, or when the pass could not be given.
     */
    private void claim(Player player, ItemStack held, String passId) {
        UUID uuid = player.getUniqueId();
        if (!claiming.add(uuid)) {
            return;
        }
        ItemStack one = held.clone();
        one.setAmount(1);
        held.setAmount(held.getAmount() - 1);
        Runnable giveBack = () -> scheduler.runForEntity(player, () -> PassHeadItem.hand(player, one));
        report(player, passes.hasPass(Account.player(uuid), passId).thenCompose(owned -> {
            if (!owned) {
                return activate(player, passId).thenRun(() ->
                    log.record(LogDraft.audit("pass.key_used").player(uuid).with("pass", passId)));
            }
            giveBack.run();
            return activate(player, passId);
        }).whenComplete((done, failure) -> {
            claiming.remove(uuid);
            if (failure != null) {
                // The pass may be stored although a later step failed, so the key returns only when it is not.
                passes.hasPass(Account.player(uuid), passId).thenAccept(owned -> {
                    if (!owned) {
                        giveBack.run();
                    }
                });
            }
        }));
    }

    private CompletableFuture<Void> activate(Player player, String passId) {
        return passes.setActivePass(Account.player(player.getUniqueId()), passId)
            .thenRun(() -> replies.send(player, "§aActivated pass §f" + passId + "§a for you."))
            .exceptionallyCompose(error -> {
                if (error.getCause() instanceof PassEndedException) {
                    replies.send(player, "§cThat pass has ended. Your active pass stays as it is.");
                    return CompletableFuture.completedFuture(null);
                }
                return CompletableFuture.failedFuture(error);
            });
    }

    private void report(Player player, CompletableFuture<Void> work) {
        replies.reportFailure(player, "§cCould not activate that pass. Please try again.", work);
    }
}
