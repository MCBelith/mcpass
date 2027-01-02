package io.github.mcbelith.mcpass.bukkit.gui;

import io.github.mcbelith.mcpass.api.model.RewardSlot;
import io.github.mcbelith.mcpass.bukkit.util.Replies;
import io.github.mcbelith.mcpass.common.MCPassProvider;
import io.github.mcbelith.mcpass.common.cache.PassPageMemory;
import io.github.mcengine.mclibs.bukkit.item.PluginItemLookup;
import io.github.mcengine.mclibs.bukkit.item.SkullTextures;
import io.github.mcengine.mclibs.bukkit.item.StoredItems;
import io.github.mcengine.mclibs.bukkit.scheduler.PlatformScheduler;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryView;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.SkullMeta;

import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;

/**
 * The menu an operator lays out the items of a pass in.
 *
 * <p>The slots 10 to 16 and 18 to 44 can be edited freely; Save in the control bar stores them
 * as one page, each item in its slot, and opens the page again so that the menu
 * shows what was stored. Only the open page is loaded, and
 * {@link PassPageMemory} keeps it for a while after the last operator left.</p>
 */
public final class PassItemEditor {

    private static final String OPEN_FAILED = "§cCould not open the pass editor. Please try again.";
    private static final int COUNTDOWN_SLOT = MenuLayout.CONTENT_SLOTS;
    private static final int SAVE_SLOT = MenuLayout.CONTENT_SLOTS + 1;

    private final PlatformScheduler scheduler;
    private final MCPassProvider passes;
    private final PassDefinitionActions definitions;
    private final PassPageMemory pages;
    private final Replies replies;

    /**
     * Creates the editor.
     * @param scheduler Reaches the thread that owns a player.
     * @param passes The MCPass API.
     * @param definitions Creates passes and sets their heads.
     * @param pages Keeps opened pages in memory.
     * @param replies Sends answers from any thread.
     */
    public PassItemEditor(PlatformScheduler scheduler, MCPassProvider passes, PassDefinitionActions definitions,
                          PassPageMemory pages, Replies replies) {
        this.scheduler = scheduler;
        this.passes = passes;
        this.definitions = definitions;
        this.pages = pages;
        this.replies = replies;
    }

    /**
     * Opens the editor of a pass, creating the pass when it does not exist.
     * @param player The operator.
     * @param passId The pass id.
     * @param canCreate Whether the operator may create a pass.
     */
    public void openOrCreate(Player player, String passId, boolean canCreate) {
        replies.reportFailure(player, OPEN_FAILED, passes.getPassDefinition(passId).thenCompose(existing -> {
            if (existing.isEmpty() && !canCreate) {
                replies.send(player, "§cYou do not have permission to create the pass §f" + passId + "§c.");
                return CompletableFuture.completedFuture(null);
            }
            return (existing.isPresent() ? CompletableFuture.<Void>completedFuture(null) : definitions.save(passId, ""))
                .thenRun(() -> open(player, passId, 1));
        }));
    }

    /**
     * Opens a page of the editor.
     * @param player The operator.
     * @param passId The pass id.
     * @param page The one-based page.
     */
    public void open(Player player, String passId, int page) {
        String kept = pages.get(passId, page);
        CompletableFuture<String> contents = kept != null ? CompletableFuture.completedFuture(kept)
            : passes.getPassItems(passId, page).thenApply(stored -> stored.orElse(""));
        replies.reportFailure(player, OPEN_FAILED,
            passes.getPassItemPageCount(passId).thenAcceptBoth(contents, (pageCount, stored) -> {
                ItemStack[] items = StoredItems.decode(stored, MenuLayout.CONTENT_SLOTS);
                scheduler.runForEntity(player, () -> show(player, passId, page, pageCount, stored, items));
            }));
    }

    /**
     * Reports whether a slot of the menu holds no reward: the control bar, 0 to 9 and 17.
     * @param slot The raw slot.
     * @return True for a slot an operator cannot change.
     */
    public boolean isControlSlot(int slot) {
        return slot >= 0 && slot < MenuLayout.SIZE && !RewardSlot.isNumber(slot);
    }

    /**
     * Handles a click in the control bar.
     * @param player The operator.
     * @param holder The editor page.
     * @param slot The clicked slot.
     * @param cursor The item the operator holds, possibly null.
     */
    public void clickControl(Player player, PassEditorHolder holder, int slot, ItemStack cursor) {
        switch (slot) {
            case SAVE_SLOT -> save(player, holder);
            case MenuLayout.CENTER_SLOT -> setHead(player, holder, cursor);
            case MenuLayout.PREV_SLOT -> {
                if (holder.page > 1) {
                    open(player, holder.passId, holder.page - 1);
                }
            }
            case MenuLayout.NEXT_SLOT -> {
                if (holder.hasNext) {
                    open(player, holder.passId, holder.page + 1);
                }
            }
            default -> { }
        }
    }

    /**
     * Handles a click on a placeholder in the content rows: puts the held item
     * there, so that the operator never holds a placeholder.
     * @param view The open editor.
     * @param slot The clicked slot.
     * @return True when the slot held a placeholder, so the click must be cancelled.
     */
    public boolean replacePlaceholder(InventoryView view, int slot) {
        Inventory top = view.getTopInventory();
        ItemStack current = top.getItem(slot);
        if (current == null || !GuiItems.filler().isSimilar(current)) {
            return false;
        }
        ItemStack cursor = view.getCursor();
        if (cursor != null && cursor.getType() != Material.AIR) {
            top.setItem(slot, cursor.clone());
            view.setCursor(null);
        }
        return true;
    }

    /**
     * Starts the countdown of a page an operator left.
     * @param holder The closed editor page.
     */
    public void release(PassEditorHolder holder) {
        pages.release(holder.passId, holder.page, System.currentTimeMillis());
    }

    private void show(Player player, String passId, int page, int pageCount, String contents, ItemStack[] items) {
        pages.put(passId, page, contents);
        pages.acquire(passId, page);

        // A new page can be started once the last one holds an item.
        boolean hasNext = page < pageCount || Arrays.stream(items).anyMatch(Objects::nonNull);
        Inventory inventory = new PassEditorHolder(passId, page, hasNext)
            .createInventory("§8Pass " + GuiItems.title(passId) + " Editor - Page " + page);
        MenuLayout.fill(inventory, 0, MenuLayout.SIZE);
        for (int slot = 0; slot < Math.min(items.length, MenuLayout.CONTENT_SLOTS); slot++) {
            if (items[slot] != null && RewardSlot.isNumber(slot)) {
                inventory.setItem(slot, items[slot]);
            }
        }
        inventory.setItem(COUNTDOWN_SLOT, countdownItem());
        inventory.setItem(SAVE_SLOT, GuiItems.button(Material.EMERALD_BLOCK, "§aSave",
            List.of("§7Save this page's items", "§7and re-open the editor")));
        inventory.setItem(MenuLayout.CENTER_SLOT, GuiItems.button(Material.PLAYER_HEAD, "§bSet Custom Head",
            List.of("§7Hold a player head and click", "§7to use its texture as this",
                "§7pass's head in the menus")));
        if (page > 1) {
            inventory.setItem(MenuLayout.PREV_SLOT, GuiItems.button(Material.ARROW, "§aPrevious Page",
                List.of("§7Edit page " + (page - 1))));
        }
        if (hasNext) {
            inventory.setItem(MenuLayout.NEXT_SLOT, GuiItems.button(Material.ARROW, "§aNext Page",
                List.of("§7Edit page " + (page + 1), "§8A new page is created when saved")));
        }
        player.openInventory(inventory);
    }

    private ItemStack countdownItem() {
        long minutes = Math.max(1, (pages.retentionMillis() + 59_999L) / 60_000L);
        return GuiItems.button(Material.CLOCK, "§bPage kept in memory", List.of("§7Only the open page is loaded.",
            "§7It is dropped §f" + minutes + "m §7after the", "§7last operator leaves this page."));
    }

    private void save(Player player, PassEditorHolder holder) {
        // A pane an operator placed keeps its tooltip, so it is not a placeholder.
        ItemStack filler = GuiItems.filler();
        ItemStack[] items = Arrays.copyOf(holder.getInventory().getContents(), MenuLayout.CONTENT_SLOTS);
        for (int slot = 0; slot < items.length; slot++) {
            if (items[slot] != null && (!RewardSlot.isNumber(slot) || filler.isSimilar(items[slot]))) {
                items[slot] = null;
            }
            if (items[slot] != null && PluginItemLookup.isUnique(player.getServer(), items[slot])) {
                replies.send(player, "§cThe item at " + slot + " exists only once, so every player would get the same one, "
                    + "such as a used backpack. Put a new one there.");
                return;
            }
        }
        replies.reportFailure(player, "§cCould not save the pass items. Please try again.",
            CompletableFuture.completedFuture(items).thenApply(StoredItems::encode)
                .thenCompose(contents -> passes.savePassItems(holder.passId, holder.page, contents).thenRun(() -> {
                    pages.put(holder.passId, holder.page, contents);
                    replies.send(player, "§aSaved page §f" + holder.page + " §aof pass §f" + holder.passId + "§a.");
                    open(player, holder.passId, holder.page);
                })));
    }

    private void setHead(Player player, PassEditorHolder holder, ItemStack cursor) {
        if (cursor == null || !(cursor.getItemMeta() instanceof SkullMeta skull)
                || cursor.getType() != Material.PLAYER_HEAD) {
            replies.send(player, "§cHold a player head, then click Set Custom Head.");
            return;
        }
        Optional<String> texture = SkullTextures.read(skull);
        if (texture.isEmpty()) {
            replies.send(player, "§cThat head has no custom texture to copy.");
            return;
        }
        replies.reportFailure(player, "§cCould not save the pass head. Please try again.",
            definitions.save(holder.passId, texture.get()).thenRun(() -> {
                replies.send(player, "§aSet the head for pass §f" + holder.passId + " §afrom the held item.");
                open(player, holder.passId, holder.page);
            }));
    }
}
