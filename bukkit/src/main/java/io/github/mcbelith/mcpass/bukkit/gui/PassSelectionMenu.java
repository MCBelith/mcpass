package io.github.mcbelith.mcpass.bukkit.gui;

import io.github.mcbelith.mcpass.api.model.MCPassDefinition;
import io.github.mcbelith.mcpass.bukkit.util.Replies;
import io.github.mcbelith.mcpass.common.MCPassProvider;
import io.github.mcengine.mclibs.bukkit.scheduler.PlatformScheduler;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;

import java.util.List;
import java.util.Optional;

/**
 * The read-only menu an operator picks the pass to edit from.
 */
public final class PassSelectionMenu {

    private final PlatformScheduler scheduler;
    private final MCPassProvider passes;
    private final PassHeadResolver heads;
    private final Replies replies;

    /**
     * Creates the menu.
     * @param scheduler Reaches the thread that owns a player.
     * @param passes The pass storage facade.
     * @param heads Builds the pass heads.
     * @param replies Sends answers from any thread.
     */
    public PassSelectionMenu(PlatformScheduler scheduler, MCPassProvider passes, PassHeadResolver heads,
                             Replies replies) {
        this.scheduler = scheduler;
        this.passes = passes;
        this.heads = heads;
        this.replies = replies;
    }

    /**
     * Opens the first page.
     * @param player The operator.
     */
    public void open(Player player) {
        replies.reportFailure(player, "§cCould not read the passes. Please try again.",
            passes.getPassDefinitions().thenAccept(definitions -> {
                List<String> ids = definitions.stream().map(MCPassDefinition::getId).toList();
                scheduler.runForEntity(player, () -> openPage(player, ids, 0));
            }));
    }

    /**
     * Handles a click: turns the page, or picks a pass.
     * @param player The operator.
     * @param holder The menu.
     * @param slot The clicked slot.
     * @return The id of the picked pass, empty when the slot holds none.
     */
    public Optional<String> click(Player player, PassSelectionHolder holder, int slot) {
        MenuLayout.pageTurn(slot, holder.page, holder.passIds.size())
            .ifPresent(page -> openPage(player, holder.passIds, page));
        int index = holder.page * MenuLayout.CONTENT_SLOTS + slot;
        return slot >= 0 && slot < MenuLayout.CONTENT_SLOTS && index < holder.passIds.size()
            ? Optional.of(holder.passIds.get(index)) : Optional.empty();
    }

    private void openPage(Player player, List<String> ids, int requestedPage) {
        int page = MenuLayout.clamp(requestedPage, ids.size());
        Inventory inventory = new PassSelectionHolder(ids, page)
            .createInventory("§8Pass Editor - Page " + (page + 1));

        MenuLayout.fill(inventory, 0, MenuLayout.CONTENT_SLOTS);
        int first = page * MenuLayout.CONTENT_SLOTS;
        for (int slot = 0; slot < MenuLayout.CONTENT_SLOTS && first + slot < ids.size(); slot++) {
            String id = ids.get(first + slot);
            inventory.setItem(slot, heads.resolve(id, "§b" + GuiItems.title(id),
                List.of("§7Pass id: §f" + id, "§8Click to edit this pass's items")));
        }
        MenuLayout.setControls(inventory, page, ids.size());
        if (ids.isEmpty()) {
            inventory.setItem(MenuLayout.CONTENT_SLOTS / 2, GuiItems.button(Material.BOOK, "§7No passes yet",
                List.of("§8Create one with /mcpass editor <passId>")));
        }
        player.openInventory(inventory);
    }
}
