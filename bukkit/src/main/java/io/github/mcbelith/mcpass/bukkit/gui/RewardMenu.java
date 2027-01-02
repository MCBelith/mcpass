package io.github.mcbelith.mcpass.bukkit.gui;

import io.github.mcbelith.mcpass.api.model.PassSeason;
import io.github.mcbelith.mcpass.api.model.RewardSlot;
import io.github.mcbelith.mcpass.bukkit.reward.RewardItems;
import io.github.mcbelith.mcpass.bukkit.util.Replies;
import io.github.mcbelith.mcpass.common.MCPassProvider;
import io.github.mcbelith.mcpass.common.PassEndedException;
import io.github.mcbelith.mcpass.common.reward.PassRewards;
import io.github.mcengine.mclibs.api.account.Account;
import io.github.mcengine.mclibs.bukkit.scheduler.PlatformScheduler;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

/** The menu of the rewards of a pass, where a player sees what each costs and unlocks it with a click, in any order. */
public final class RewardMenu {

    private static final String UNREADABLE = "§cCould not open the rewards. Please try again.";

    private final PlatformScheduler scheduler;
    private final MCPassProvider passes;
    private final RewardItems items;
    private final PassHeadResolver heads;
    private final Replies replies;

    /**
     * Creates the menu.
     * @param scheduler Reaches the thread that owns a player.
     * @param passes The MCPass API.
     * @param items The items of passes.
     * @param heads Builds the pass heads.
     * @param replies Sends answers from any thread.
     */
    public RewardMenu(PlatformScheduler scheduler, MCPassProvider passes, RewardItems items, PassHeadResolver heads,
                      Replies replies) {
        this.scheduler = scheduler;
        this.passes = passes;
        this.items = items;
        this.heads = heads;
        this.replies = replies;
    }

    /**
     * Opens the rewards of the active pass.
     * @param player The player.
     */
    public void openActive(Player player) {
        replies.reportFailure(player, UNREADABLE, passes.getActivePass(account(player)).thenAccept(active ->
            active.ifPresentOrElse(pass -> open(player, pass.getMcpassId(), 1),
                () -> replies.send(player, "§7You have no active pass. Name one: §f/mcpass rewards <passId>"))));
    }

    /**
     * Opens a page of the rewards of a pass.
     * @param player The player, who does not have to own the pass.
     * @param passId The pass id in lower case.
     * @param page The one-based page.
     */
    public void open(Player player, String passId, int page) {
        replies.reportFailure(player, UNREADABLE, passes.getPassDefinition(passId).thenCompose(definition -> {
            if (definition.isEmpty()) {
                replies.send(player, "§cThere is no pass named §f" + passId + "§c.");
                return CompletableFuture.completedFuture(null);
            }
            CompletableFuture<Integer> pageCount = passes.getPassItemPageCount(passId);
            CompletableFuture<Map<Integer, ItemStack>> there = items.read(passId, page);
            return passes.getRewards(account(player), passId).thenCompose(rewards ->
                pageCount.thenAcceptBoth(there, (count, found) ->
                    scheduler.runForEntity(player, () -> show(player, rewards, page, count, found))));
        }));
    }

    /**
     * Handles a click in the menu.
     * @param player The player who clicked.
     * @param holder The menu.
     * @param slot The clicked slot.
     */
    public void click(Player player, RewardMenuHolder holder, int slot) {
        String passId = holder.rewards.passId();
        if (slot == MenuLayout.PREV_SLOT && holder.page > 1) {
            open(player, passId, holder.page - 1);
        } else if (slot == MenuLayout.NEXT_SLOT && holder.page < holder.pageCount) {
            open(player, passId, holder.page + 1);
        } else if (slot == MenuLayout.CENTER_SLOT && holder.rewards.owned() && !holder.rewards.active()) {
            activate(player, holder);
        } else if (holder.numbers.contains(slot)) {
            passes.unlockReward(account(player), passId, new RewardSlot(holder.page, slot)).thenAccept(result -> {
                replies.send(player, (result.isDone() ? "§a" : "§c") + result.text());
                if (result.isDone()) {
                    refresh(player, holder);
                }
            });
        }
    }

    private void activate(Player player, RewardMenuHolder holder) {
        String passId = holder.rewards.passId();
        replies.reportFailure(player, "§cCould not activate that pass. Please try again.",
            passes.setActivePass(account(player), passId).thenRun(() -> {
                replies.send(player, "§aActivated pass §f" + heads.title(passId) + "§a.");
                refresh(player, holder);
            }).exceptionallyCompose(error -> {
                if (error.getCause() instanceof PassEndedException) {
                    replies.send(player, "§cThat pass has ended.");
                    return CompletableFuture.completedFuture(null);
                }
                return CompletableFuture.failedFuture(error);
            }));
    }

    /** Draws the page again, unless the player closed it meanwhile. */
    private void refresh(Player player, RewardMenuHolder holder) {
        scheduler.runForEntity(player, () -> {
            if (player.getOpenInventory().getTopInventory().getHolder() == holder) {
                open(player, holder.rewards.passId(), holder.page);
            }
        });
    }

    private void show(Player player, PassRewards rewards, int page, int pageCount, Map<Integer, ItemStack> there) {
        Inventory inventory = new RewardMenuHolder(rewards, page, pageCount, there.keySet())
            .createInventory("§8" + heads.title(rewards.passId()) + " Rewards - Page " + page);
        MenuLayout.fill(inventory, 0, MenuLayout.SIZE);
        there.forEach((number, item) -> inventory.setItem(number, reward(item, rewards, new RewardSlot(page, number))));
        inventory.setItem(MenuLayout.CENTER_SLOT, heads.resolve(rewards.passId(), "§b" + heads.title(rewards.passId()),
            passLore(rewards)));
        if (page > 1) {
            inventory.setItem(MenuLayout.PREV_SLOT, GuiItems.button(Material.ARROW, "§aPrevious Page",
                List.of("§7Go to page " + (page - 1))));
        }
        if (page < pageCount) {
            inventory.setItem(MenuLayout.NEXT_SLOT, GuiItems.button(Material.ARROW, "§aNext Page",
                List.of("§7Go to page " + (page + 1))));
        }
        player.openInventory(inventory);
    }

    /** The item itself with its cost below its own lore. */
    private static ItemStack reward(ItemStack item, PassRewards rewards, RewardSlot slot) {
        ItemStack shown = item.clone();
        ItemMeta meta = shown.getItemMeta();
        if (meta == null) {
            return shown;
        }
        List<String> lore = new ArrayList<>(meta.hasLore() ? meta.getLore() : List.of());
        lore.add("§8Reward " + slot.number());
        Boolean collected = rewards.unlocked().get(slot);
        if (collected == null) {
            List<String> cost = rewards.cost(slot).lines(rewards.progress());
            lore.add(cost.isEmpty() ? "§aFree" : "§7Needs:");
            cost.forEach(line -> lore.add("§8- §f" + line));
            lore.add(hint(rewards));
        } else {
            lore.add(collected ? "§aYou have it" : "§eUnlocked. Click to take it");
        }
        meta.setLore(lore);
        shown.setItemMeta(meta);
        return shown;
    }

    private static String hint(PassRewards rewards) {
        if (!rewards.owned()) {
            return "§cYou do not own this pass";
        }
        if (!rewards.season().isRunning()) {
            return rewards.season().hasEnded() ? "§cThe pass has ended" : "§cThe pass has not started";
        }
        return rewards.active() ? "§eClick to unlock" : "§cActivate the pass first";
    }

    private static List<String> passLore(PassRewards rewards) {
        PassSeason season = rewards.season();
        List<String> lore = new ArrayList<>();
        if (season.isUpcoming()) {
            lore.add("§7Starts in: §f" + left(season.starts()));
        }
        lore.add(season.ends() == null ? "§7No end" : season.hasEnded() ? "§cEnded" : "§7Ends in: §f" + left(season.ends()));
        if (rewards.owned()) {
            lore.add("§7Points: §f" + rewards.points());
            lore.add(rewards.active() ? "§aActive" : "§eClick to activate");
        } else {
            lore.add("§cYou do not own this pass");
        }
        return lore;
    }

    private static String left(Instant at) {
        return GuiItems.length(Duration.between(Instant.now(), at));
    }

    private static Account account(Player player) {
        return Account.player(player.getUniqueId());
    }
}
