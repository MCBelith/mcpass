package io.github.mcbelith.mcpass.bukkit.gui;

import io.github.mcbelith.mcpass.api.model.MCPassDefinition;
import io.github.mcbelith.mcpass.bukkit.scheduler.Schedulers;
import io.github.mcbelith.mcpass.bukkit.util.InventorySerialization;
import io.github.mcbelith.mcpass.bukkit.util.SkullTextures;
import io.github.mcbelith.mcpass.common.MCPassProvider;
import io.github.mcbelith.mcpass.common.cache.PassPageMemory;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.SkullMeta;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;

/**
 * Builds and drives the two-tier in-game pass editor.
 *
 * <p><strong>Selection menu.</strong> A read-only, paginated list of every pass
 * definition; clicking a pass opens its item editor.</p>
 *
 * <p><strong>Item editor.</strong> A six-row menu whose top five rows (slots
 * 0–44) are a freely editable canvas and whose bottom row is a control bar
 * padded with tooltip-less black stained glass filler. The bar carries an
 * in-memory countdown (slot 45) and Save (slot 46), plus the centered controls:
 * Previous Page (slot 48), Set Custom Head (slot 49), and Next Page (slot 50).
 * The two page arrows appear only when there is a page to turn to, and the page
 * number is shown in the title rather than an item. An operator lays items out in
 * any slot; Save serializes the canvas to Base64 — preserving each item's exact
 * slot — writes it to the {@code mcpass_items} page, and immediately re-opens the
 * same page so the on-screen state always matches what was stored. Set Custom
 * Head copies the texture of a player head the operator is holding onto the pass,
 * so a pass head can be set entirely in-game.</p>
 *
 * <p>Only the page an operator opens is loaded into RAM. The loaded page is kept
 * by a shared {@link PassPageMemory}: it stays while anyone is viewing it and for
 * a configurable window after the last viewer leaves, and the editor shows that
 * countdown so operators know how long the page lingers in memory.</p>
 */
public final class PassEditorService {

    /**
     * Slots per inventory row.
     */
    private static final int ROW = 9;

    /**
     * The editor and selection menus are always six rows.
     */
    private static final int SIZE = 6 * ROW;

    /**
     * Editable/content slots: the top five rows. The bottom row is the control
     * bar.
     */
    public static final int CONTENT_SLOTS = SIZE - ROW;

    /**
     * First slot of the control bar (bottom row).
     */
    private static final int CONTROL_BASE = CONTENT_SLOTS;

    /**
     * Control bar slot of the in-memory countdown indicator.
     */
    public static final int COUNTDOWN_SLOT = CONTROL_BASE;

    /**
     * Control bar slot of the Save button.
     */
    public static final int SAVE_SLOT = CONTROL_BASE + 1;

    /**
     * Control bar slot of the Previous Page button (id 48), shown only when a
     * previous page exists.
     */
    public static final int PREV_SLOT = CONTROL_BASE + 3;

    /**
     * Control bar slot of the Set Custom Head button (id 49).
     */
    public static final int HEAD_SLOT = CONTROL_BASE + 4;

    /**
     * Control bar slot of the Next Page button (id 50), shown only when a
     * further page exists.
     */
    public static final int NEXT_SLOT = CONTROL_BASE + 5;

    /**
     * Content slots on a selection page (the top five rows).
     */
    private static final int SELECTION_SLOTS = CONTENT_SLOTS;

    /**
     * The pass provider used to read and write definitions and item pages.
     */
    private final MCPassProvider provider;

    /**
     * Resolves the display head for a pass in the selection menu.
     */
    private final PassHeadResolver heads;

    /**
     * Keeps only the item page an operator is viewing in memory, and for a
     * configurable window after they leave it.
     */
    private final PassPageMemory pageMemory;

    /**
     * Creates the editor service.
     * @param provider The pass provider.
     * @param heads The head resolver used to render passes in the selection menu.
     * @param pageMemory The in-memory retention for opened item pages.
     */
    public PassEditorService(MCPassProvider provider, PassHeadResolver heads, PassPageMemory pageMemory) {
        this.provider = provider;
        this.heads = heads;
        this.pageMemory = pageMemory;
    }

    // --- Selection menu ---

    /**
     * Loads every pass definition and opens the selection menu for the player.
     * @param player The viewer.
     */
    public void openSelection(Player player) {
        provider.getPassDefinitions().thenAccept(definitions -> {
            List<String> ids = new ArrayList<>();
            for (MCPassDefinition definition : definitions) {
                ids.add(definition.getId());
            }
            Schedulers.runForEntity(player, () -> openSelectionPage(player, ids, 0));
        });
    }

    /**
     * Builds one page of the selection menu and opens it. Must run on the
     * player's owning thread.
     * @param player The viewer.
     * @param ids The full ordered list of pass ids.
     * @param requestedPage The zero-based page to show.
     */
    public void openSelectionPage(Player player, List<String> ids, int requestedPage) {
        int total = ids.size();
        int pageCount = Math.max(1, (int) Math.ceil(total / (double) SELECTION_SLOTS));
        int page = Math.max(0, Math.min(requestedPage, pageCount - 1));

        PassSelectionHolder holder = new PassSelectionHolder(ids, page);
        String title = "§8Pass Editor - Page " + (page + 1);
        Inventory inventory = Bukkit.createInventory(holder, SIZE, title);
        holder.setInventory(inventory);

        int start = page * SELECTION_SLOTS;
        for (int slot = 0; slot < SELECTION_SLOTS; slot++) {
            int index = start + slot;
            if (index < total) {
                String id = ids.get(index);
                inventory.setItem(slot, heads.resolve(id, "§b" + capitalize(id),
                    List.of("§7Pass id: §f" + id, "§8Click to edit this pass's items")));
            } else {
                inventory.setItem(slot, GuiItems.filler());
            }
        }

        // Control bar: the Previous (id 48) and Next (id 50) arrows, shown only
        // when there is a page to turn to. The page number is in the title.
        for (int slot = CONTROL_BASE; slot < SIZE; slot++) {
            inventory.setItem(slot, GuiItems.filler());
        }
        if (page > 0) {
            inventory.setItem(PREV_SLOT, GuiItems.button(Material.ARROW, "§aPrevious Page",
                List.of("§7Go to page " + page)));
        }
        if (page < pageCount - 1) {
            inventory.setItem(NEXT_SLOT, GuiItems.button(Material.ARROW, "§aNext Page",
                List.of("§7Go to page " + (page + 2))));
        }

        if (total == 0) {
            inventory.setItem(SELECTION_SLOTS / 2, GuiItems.button(Material.BOOK,
                "§7No passes yet",
                List.of("§8Create one with /mcpass editor <passId>")));
        }

        player.openInventory(inventory);
    }

    /**
     * Maps a clicked selection content slot to the pass id it represents.
     * @param holder The selection holder.
     * @param rawSlot The clicked raw slot.
     * @return The pass id, or null when the slot holds no pass.
     */
    public String selectedPassAt(PassSelectionHolder holder, int rawSlot) {
        if (rawSlot < 0 || rawSlot >= SELECTION_SLOTS) {
            return null;
        }
        int index = holder.getPage() * SELECTION_SLOTS + rawSlot;
        List<String> ids = holder.getPassIds();
        return index < ids.size() ? ids.get(index) : null;
    }

    /**
     * Reports the selection navigation action for a clicked slot.
     * @param holder The selection holder.
     * @param rawSlot The clicked raw slot.
     * @return The navigation action.
     */
    public Nav selectionNavAt(PassSelectionHolder holder, int rawSlot) {
        int total = holder.getPassIds().size();
        int pageCount = Math.max(1, (int) Math.ceil(total / (double) SELECTION_SLOTS));
        if (rawSlot == PREV_SLOT && holder.getPage() > 0) {
            return Nav.PREVIOUS;
        }
        if (rawSlot == NEXT_SLOT && holder.getPage() < pageCount - 1) {
            return Nav.NEXT;
        }
        return Nav.NONE;
    }

    /**
     * Opens the editor for a pass, creating its definition first when it does not
     * exist yet, so an operator can define a brand-new pass by name. Creating a
     * new pass id requires the caller to hold the create permission; editing an
     * existing pass does not.
     * @param player The viewer.
     * @param passId The pass id, opened at page one.
     * @param canCreate Whether the caller may create a pass id that does not
     *                  exist yet.
     */
    public void openOrCreate(Player player, String passId, boolean canCreate) {
        String id = passId.toLowerCase(Locale.ROOT);
        provider.getPassDefinition(id).thenAccept(existing -> {
            if (existing.isEmpty()) {
                if (!canCreate) {
                    message(player, "§cYou do not have permission to create the pass §f" + id + "§c.");
                    return;
                }
                provider.savePassDefinition(id, "").thenRun(() -> {
                    heads.put(id, "");
                    openEditor(player, id, 1);
                });
            } else {
                openEditor(player, id, 1);
            }
        });
    }

    /**
     * Creates a new pass definition from a pass id and an optional Base64 head
     * texture. A blank texture leaves the pass with the default plain Player
     * Head. Reports back to the sender (player or console) and refuses to
     * overwrite a pass that already exists.
     * @param sender The command sender to report to.
     * @param passId The pass id to create.
     * @param headTexture The Base64 head texture, or blank for the default head.
     */
    public void createPass(CommandSender sender, String passId, String headTexture) {
        String id = passId.toLowerCase(Locale.ROOT);
        String texture = headTexture == null ? "" : headTexture;
        provider.getPassDefinition(id).thenAccept(existing -> {
            if (existing.isPresent()) {
                sendMessage(sender, "§cPass §f" + id + " §calready exists.");
                return;
            }
            provider.savePassDefinition(id, texture).thenRun(() -> {
                heads.put(id, texture);
                sendMessage(sender, "§aCreated pass §f" + id
                    + (texture.isBlank() ? " §awith the default head." : " §awith a custom head."));
            }).exceptionally(ex -> {
                sendMessage(sender, "§cCould not create the pass. Please try again.");
                return null;
            });
        });
    }

    /**
     * Sets a pass's head texture and refreshes the cache so menus reflect it.
     * @param player The operator.
     * @param passId The pass id.
     * @param headTexture The Base64 head texture value.
     */
    public void setTexture(Player player, String passId, String headTexture) {
        String id = passId.toLowerCase(Locale.ROOT);
        provider.savePassDefinition(id, headTexture).thenRun(() -> {
            heads.put(id, headTexture);
            message(player, "§aSet the head texture for pass §f" + id + "§a.");
        }).exceptionally(ex -> {
            message(player, "§cCould not save the pass texture.");
            return null;
        });
    }

    // --- Item editor ---

    /**
     * Reads the stored page (and highest page index) for a pass and opens the
     * item editor for it.
     * @param player The viewer.
     * @param passId The pass id to edit.
     * @param page The one-based page to open.
     */
    public void openEditor(Player player, String passId, int page) {
        int target = Math.max(1, page);
        // Only the opened page is loaded, and it is reused from memory while it is
        // still retained rather than re-read from the database.
        String cached = pageMemory.get(passId, target);
        CompletableFuture<String> contentsFuture = cached != null
            ? CompletableFuture.completedFuture(cached)
            : provider.getPassItems(passId, target).thenApply(contents -> contents.orElse(""));
        provider.getPassItemPageCount(passId).thenCombine(contentsFuture, (count, contents) -> {
            ItemStack[] items = InventorySerialization.fromBase64(contents);
            int pageCount = Math.max(count, target);
            Schedulers.runForEntity(player, () ->
                buildAndOpenEditor(player, passId, target, pageCount, contents, items));
            return null;
        });
    }

    /**
     * Builds one editor page and opens it. Must run on the player's owning thread.
     * @param player The viewer.
     * @param passId The pass id.
     * @param page The one-based page.
     * @param pageCount The highest known page index.
     * @param contents The loaded page contents (Base64) to retain in memory.
     * @param items The stored item layout for the page.
     */
    private void buildAndOpenEditor(Player player, String passId, int page, int pageCount,
                                    String contents, ItemStack[] items) {
        // Retain this page and reset its eviction countdown: the operator is now
        // viewing it, so it must not be dropped from memory until they leave.
        pageMemory.put(passId, page, contents);
        pageMemory.acquire(passId, page);

        // A page can be turned to when it is an already-saved further page, or a
        // new page justified by the current page holding at least one item — so
        // the Next arrow only appears when there is somewhere to go.
        boolean hasNext = page < pageCount || pageHasContent(items);
        PassEditorHolder holder = new PassEditorHolder(passId, page, hasNext);
        String title = "§8Pass " + capitalize(passId) + " Editor - Page " + page;
        Inventory inventory = Bukkit.createInventory(holder, SIZE, title);
        holder.setInventory(inventory);

        // Content canvas: restore stored items in their exact slots and fill
        // every empty slot with a tooltip-less black stained glass pane. The
        // fillers are placeholders only — they are stripped again on save — but
        // they give the canvas a clean look and mark the editable area.
        int restored = Math.min(items.length, CONTENT_SLOTS);
        for (int slot = 0; slot < CONTENT_SLOTS; slot++) {
            ItemStack stored = slot < restored ? items[slot] : null;
            inventory.setItem(slot, stored != null ? stored : GuiItems.filler());
        }

        // Control bar: Save at slot 46, then the centered Previous (48) / Set
        // Custom Head (49) / Next (50) controls. Page arrows appear only when
        // there is a page to turn to; the page number is in the title.
        for (int slot = CONTROL_BASE; slot < SIZE; slot++) {
            inventory.setItem(slot, GuiItems.filler());
        }
        inventory.setItem(COUNTDOWN_SLOT, countdownItem());
        inventory.setItem(SAVE_SLOT, GuiItems.button(Material.EMERALD_BLOCK, "§aSave",
            List.of("§7Save this page's items", "§7and re-open the editor")));
        if (page > 1) {
            inventory.setItem(PREV_SLOT, GuiItems.button(Material.ARROW, "§aPrevious Page",
                List.of("§7Edit page " + (page - 1))));
        }
        inventory.setItem(HEAD_SLOT, GuiItems.button(Material.PLAYER_HEAD, "§bSet Custom Head",
            List.of("§7Hold a player head and click", "§7to use its texture as this",
                "§7pass's head in the menus")));
        if (hasNext) {
            inventory.setItem(NEXT_SLOT, GuiItems.button(Material.ARROW, "§aNext Page",
                List.of("§7Edit page " + (page + 1), "§8A new page is created when saved")));
        }

        player.openInventory(inventory);
    }

    /**
     * Reports whether a stored page layout holds at least one item.
     * @param items The deserialized page layout.
     * @return true when any slot holds an item.
     */
    private static boolean pageHasContent(ItemStack[] items) {
        for (ItemStack item : items) {
            if (item != null) {
                return true;
            }
        }
        return false;
    }

    /**
     * Builds the control-bar item that shows how long the open page is kept in
     * memory. The countdown only elapses once every operator has left the page,
     * so while it is open the full retention window is shown.
     * @return The countdown indicator item.
     */
    private ItemStack countdownItem() {
        long minutes = Math.max(1, (pageMemory.retentionMillis() + 59_999L) / 60_000L);
        return GuiItems.button(Material.CLOCK, "§bPage kept in memory",
            List.of("§7Only the open page is loaded.",
                "§7It is dropped §f" + minutes + "m §7after the",
                "§7last operator leaves this page."));
    }

    /**
     * Releases the operator's hold on an editor page, so its in-memory eviction
     * countdown starts once no operator is left on it. Called when the editor
     * inventory closes — which also covers changing page, since that closes the
     * previous page first.
     * @param passId The pass id of the closed page.
     * @param page The one-based page index of the closed page.
     */
    public void releasePage(String passId, int page) {
        pageMemory.release(passId, page, System.currentTimeMillis());
    }

    /**
     * Serializes the editor canvas, saves it as the pass's page, and re-opens the
     * same page once the write completes so on-screen state matches storage.
     * @param player The editor.
     * @param holder The editor holder identifying the pass and page.
     * @param topInventory The open editor inventory.
     */
    public void save(Player player, PassEditorHolder holder, Inventory topInventory) {
        // Strip the placeholder fillers so only real items — in their exact
        // slots — are persisted. A pane an operator genuinely placed keeps its
        // own (non-hidden) tooltip, so it is not similar to the filler and
        // survives.
        ItemStack fillerProto = GuiItems.filler();
        ItemStack[] canvas = new ItemStack[CONTENT_SLOTS];
        for (int slot = 0; slot < CONTENT_SLOTS; slot++) {
            ItemStack item = topInventory.getItem(slot);
            canvas[slot] = item != null && fillerProto.isSimilar(item) ? null : item;
        }
        String encoded = InventorySerialization.toBase64(canvas);
        String passId = holder.getPassId();
        int page = holder.getPage();
        provider.savePassItems(passId, page, encoded).thenRun(() -> {
            // Refresh the retained copy so the re-open (and any other viewer)
            // sees exactly what was just written, without a database round trip.
            pageMemory.put(passId, page, encoded);
            message(player, "§aSaved page §f" + page + " §aof pass §f" + passId + "§a.");
            openEditor(player, passId, page);
        }).exceptionally(ex -> {
            message(player, "§cCould not save the pass items. Please try again.");
            return null;
        });
    }

    /**
     * Reports whether a raw slot is part of the editor control bar (bottom row).
     * @param rawSlot The clicked raw slot.
     * @return true when the slot is a control-bar slot.
     */
    public boolean isControlSlot(int rawSlot) {
        return rawSlot >= CONTROL_BASE && rawSlot < SIZE;
    }

    /**
     * Reports the editor control action for a clicked control-bar slot.
     * @param holder The editor holder.
     * @param rawSlot The clicked raw slot.
     * @return The control action.
     */
    public EditorAction editorActionAt(PassEditorHolder holder, int rawSlot) {
        if (rawSlot == SAVE_SLOT) {
            return EditorAction.SAVE;
        }
        if (rawSlot == HEAD_SLOT) {
            return EditorAction.SET_HEAD;
        }
        if (rawSlot == PREV_SLOT && holder.getPage() > 1) {
            return EditorAction.PREVIOUS;
        }
        if (rawSlot == NEXT_SLOT && holder.hasNext()) {
            return EditorAction.NEXT;
        }
        return EditorAction.NONE;
    }

    /**
     * Sets a pass's head texture from a player head the operator is holding,
     * reading the head's own texture rather than a pasted Base64 string, then
     * re-opens the same editor page so the menus reflect the new head.
     * @param player The operator.
     * @param holder The editor holder identifying the pass and page.
     * @param cursor The item on the operator's cursor when Set Custom Head was
     *               clicked.
     */
    public void setHeadFromItem(Player player, PassEditorHolder holder, ItemStack cursor) {
        if (cursor == null || cursor.getType() != Material.PLAYER_HEAD
                || !(cursor.getItemMeta() instanceof SkullMeta skull)) {
            message(player, "§cHold a player head, then click Set Custom Head.");
            return;
        }
        Optional<String> texture = SkullTextures.textureFromSkull(skull);
        if (texture.isEmpty()) {
            message(player, "§cThat head has no custom texture to copy.");
            return;
        }
        String passId = holder.getPassId();
        int page = holder.getPage();
        provider.savePassDefinition(passId, texture.get()).thenRun(() -> {
            heads.put(passId, texture.get());
            message(player, "§aSet the head for pass §f" + passId + " §afrom the held item.");
            openEditor(player, passId, page);
        }).exceptionally(ex -> {
            message(player, "§cCould not save the pass head. Please try again.");
            return null;
        });
    }

    /**
     * Navigation actions for the paginated selection menu.
     */
    public enum Nav {
        /** No navigation for this slot. */
        NONE,
        /** Turn to the previous page. */
        PREVIOUS,
        /** Turn to the next page. */
        NEXT
    }

    /**
     * Control actions produced by a click on the editor control bar.
     */
    public enum EditorAction {
        /** No control action for this slot (a filler pane). */
        NONE,
        /** Save the current page. */
        SAVE,
        /** Set the pass's custom head from a held player head. */
        SET_HEAD,
        /** Edit the previous page. */
        PREVIOUS,
        /** Edit the next page. */
        NEXT
    }

    // --- Helpers ---

    /**
     * Capitalizes the first letter of a pass id for display.
     * @param value The pass id.
     * @return The capitalized value.
     */
    private static String capitalize(String value) {
        if (value == null || value.isEmpty()) {
            return "";
        }
        return value.substring(0, 1).toUpperCase(Locale.ROOT) + value.substring(1);
    }

    /**
     * Sends a message to a command sender, routing a player through their owning
     * thread and a console sender directly.
     * @param sender The recipient.
     * @param text The message.
     */
    private void sendMessage(CommandSender sender, String text) {
        if (sender instanceof Player player) {
            message(player, text);
        } else {
            sender.sendMessage(text);
        }
    }

    /**
     * Sends a message to a player on the thread that owns them.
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
