package io.github.mcbelith.mcpass.bukkit.gui;

import io.github.mcbelith.mcpass.api.model.MCPass;
import io.github.mcbelith.mcpass.bukkit.commands.PassPermissions;
import io.github.mcbelith.mcpass.bukkit.util.Replies;
import io.github.mcbelith.mcpass.common.MCPassProvider;
import io.github.mcengine.mclibs.api.account.Account;
import io.github.mcengine.mclibs.bukkit.scheduler.PlatformScheduler;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

/**
 * The read-only menus of a player's own passes: the available ones, with the
 * active pass in the control bar, and the ended ones.
 */
public final class PassGuiService {

    private static final String UNREADABLE = "§cCould not read your passes. Please try again.";
    private static final int UNAVAILABLE_SLOT = MenuLayout.SIZE - 1;

    private final PlatformScheduler scheduler;
    private final MCPassProvider passes;
    private final PassHeadResolver heads;
    private final Replies replies;
    private final RewardMenu rewards;
    private final int successPoints;

    /**
     * Creates the menus.
     * @param scheduler Reaches the thread that owns a player.
     * @param passes The MCPass API.
     * @param heads Builds the pass heads.
     * @param replies Sends answers from any thread.
     * @param rewards The menu a clicked pass opens.
     * @param successPoints The points an ended pass needs to count as succeeded.
     */
    public PassGuiService(PlatformScheduler scheduler, MCPassProvider passes, PassHeadResolver heads,
                          Replies replies, RewardMenu rewards, int successPoints) {
        this.scheduler = scheduler;
        this.passes = passes;
        this.heads = heads;
        this.replies = replies;
        this.rewards = rewards;
        this.successPoints = Math.max(1, successPoints);
    }

    /**
     * Opens the menu of a player's available passes.
     * @param player The player.
     */
    public void open(Player player) {
        Account account = Account.player(player.getUniqueId());
        replies.reportFailure(player, UNREADABLE, passes.getPasses(account).thenAccept(owned -> {
            List<MCPass> current = owned.stream().filter(pass -> !pass.hasEnded()).toList();
            List<MCPass> available = current.stream().filter(pass -> !pass.isActive()).toList();
            MCPass active = current.stream().filter(MCPass::isActive).findFirst().orElse(null);
            scheduler.runForEntity(player, () ->
                openPage(player, PassGuiType.AVAILABLE, account, available, active, 0));
        }));
    }

    /**
     * @param passId A pass id.
     * @return The name players see for it.
     */
    public String title(String passId) {
        return heads.title(passId);
    }

    /**
     * Handles a click in a menu.
     * @param player The player who clicked.
     * @param holder The menu.
     * @param slot The clicked slot.
     */
    public void click(Player player, PassGuiHolder holder, int slot) {
        MenuLayout.pageTurn(slot, holder.page, holder.passes.size()).ifPresent(page ->
            openPage(player, holder.type, holder.account, holder.passes, holder.activePass, page));
        if (holder.type == PassGuiType.AVAILABLE && slot == UNAVAILABLE_SLOT) {
            openUnavailable(player, holder.account);
        } else if (player.hasPermission(PassPermissions.REWARDS)) {
            clicked(holder, slot).ifPresent(pass -> rewards.open(player, pass.getMcpassId(), 1));
        }
    }

    private static Optional<MCPass> clicked(PassGuiHolder holder, int slot) {
        if (slot == MenuLayout.CENTER_SLOT) {
            return Optional.ofNullable(holder.activePass);
        }
        int index = holder.page * MenuLayout.CONTENT_SLOTS + slot;
        return slot >= 0 && slot < MenuLayout.CONTENT_SLOTS && index < holder.passes.size()
            ? Optional.of(holder.passes.get(index)) : Optional.empty();
    }

    private void openUnavailable(Player player, Account account) {
        replies.reportFailure(player, UNREADABLE, passes.getPasses(account).thenAccept(owned -> {
            List<MCPass> ended = owned.stream().filter(MCPass::hasEnded).toList();
            scheduler.runForEntity(player, () ->
                openPage(player, PassGuiType.UNAVAILABLE, account, ended, null, 0));
        }));
    }

    private void openPage(Player player, PassGuiType type, Account account, List<MCPass> shown,
                          MCPass activePass, int requestedPage) {
        int page = MenuLayout.clamp(requestedPage, shown.size());
        Inventory inventory = new PassGuiHolder(type, account, shown, activePass, page)
            .createInventory("§8" + type.getTitle() + " - Page " + (page + 1));

        MenuLayout.fill(inventory, 0, MenuLayout.CONTENT_SLOTS);
        int first = page * MenuLayout.CONTENT_SLOTS;
        for (int slot = 0; slot < MenuLayout.CONTENT_SLOTS && first + slot < shown.size(); slot++) {
            inventory.setItem(slot, passItem(shown.get(first + slot), type));
        }
        MenuLayout.setControls(inventory, page, shown.size());
        if (type == PassGuiType.AVAILABLE) {
            inventory.setItem(MenuLayout.CENTER_SLOT, activePassItem(activePass));
            inventory.setItem(UNAVAILABLE_SLOT, GuiItems.button(Material.CHEST, "§eUnavailable Passes",
                List.of("§7View ended passes —", "§7succeeded or expired")));
        }
        if (shown.isEmpty()) {
            inventory.setItem(MenuLayout.CONTENT_SLOTS / 2, GuiItems.button(Material.BOOK,
                type == PassGuiType.AVAILABLE ? "§7You have no available passes."
                    : "§7You have no unavailable passes.", List.of()));
        }
        player.openInventory(inventory);
    }

    private ItemStack passItem(MCPass pass, PassGuiType type) {
        List<String> lore = type == PassGuiType.AVAILABLE
            ? List.of("§7Status: §eInactive",
                "§7Points: §f" + pass.getPoints(),
                "§8Click to see its rewards")
            : List.of("§7Final status: " + (pass.getPoints() >= successPoints ? "§aSucceeded" : "§cExpired"),
                "§7Points: §f" + pass.getPoints() + " §8/ " + successPoints,
                "§7Ended: §f" + pass.getTimeEnd());
        return heads.resolve(pass.getMcpassId(), "§b" + heads.title(pass.getMcpassId()), lore);
    }

    private ItemStack activePassItem(MCPass active) {
        if (active == null) {
            return GuiItems.button(Material.BOOK, "§7No active pass", List.of("§8Activate one with its pass head"));
        }
        int percent = Math.clamp(Math.round(active.getPoints() * 100.0 / successPoints), 0, 100);
        return heads.resolve(active.getMcpassId(), "§aActive: §b" + heads.title(active.getMcpassId()), List.of(
            "§7Status: §aActive",
            "§7Points: §f" + active.getPoints(),
            "§7Progress: §f" + percent + "%",
            "§7Time left: §f" + remaining(active.getTimeEnd()),
            "§8Click to see its rewards"));
    }

    private static String remaining(Instant end) {
        if (end == null) {
            return "No expiry";
        }
        Duration left = Duration.between(Instant.now(), end);
        return left.isPositive() ? GuiItems.length(left) : "Ended";
    }
}
