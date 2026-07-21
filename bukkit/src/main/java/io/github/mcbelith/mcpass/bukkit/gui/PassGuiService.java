package io.github.mcbelith.mcpass.bukkit.gui;

import io.github.mcbelith.mcpass.api.model.MCPass;
import io.github.mcbelith.mcpass.bukkit.scheduler.Schedulers;
import io.github.mcbelith.mcpass.common.MCPassProvider;
import io.github.mcoriax.mcidentity.common.MCIdentityProvider;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.plugin.Plugin;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

/**
 * Builds and opens the two player-facing pass menus.
 *
 * <p>Both menus are a fixed six-row inventory whose top five rows (slots 0–44)
 * are the paginated content grid and whose bottom row is a control bar. The page
 * number lives in the inventory title (for example {@code Available Passes - Page
 * 1}) rather than an item, and every unused slot is a tooltip-less black stained
 * glass pane.</p>
 *
 * <ul>
 *   <li><strong>Available</strong> — owned passes that are inactive and not
 *   ended. The control bar shows Previous&nbsp;(slot 48), the active pass
 *   (slot 49), Next&nbsp;(slot 50), and a button to open the Unavailable menu
 *   (slot 53).</li>
 *   <li><strong>Unavailable</strong> — ended passes, each labelled Succeeded or
 *   Expired, with Previous&nbsp;(slot 48) and Next&nbsp;(slot 50).</li>
 * </ul>
 *
 * <p>Passes are activated only by right-clicking their Player Head, so these
 * menus are read-only; clicks drive pagination and the Unavailable button only.</p>
 */
public final class PassGuiService {

    /**
     * Slots per inventory row.
     */
    private static final int ROW = 9;

    /**
     * Both menus are always six rows.
     */
    private static final int SIZE = 6 * ROW;

    /**
     * Content slots: the top five rows. The bottom row is the control bar.
     */
    private static final int CONTENT_SLOTS = SIZE - ROW;

    /**
     * First slot of the control bar (bottom row).
     */
    private static final int CONTROL_BASE = CONTENT_SLOTS;

    /**
     * Control bar slot of the Previous Page button.
     */
    public static final int PREV_SLOT = CONTROL_BASE + 3;

    /**
     * Control bar slot of the active pass (Available menu only).
     */
    public static final int ACTIVE_SLOT = CONTROL_BASE + 4;

    /**
     * Control bar slot of the Next Page button.
     */
    public static final int NEXT_SLOT = CONTROL_BASE + 5;

    /**
     * Control bar slot of the Unavailable menu button (Available menu only).
     */
    public static final int UNAVAILABLE_SLOT = SIZE - 1;

    /**
     * The owning plugin.
     */
    private final Plugin plugin;

    /**
     * Resolves each pass's display head from its database definition.
     */
    private final PassHeadResolver heads;

    /**
     * Points required for an ended pass to count as "Succeeded".
     */
    private final int successPoints;

    /**
     * Creates the service.
     * @param plugin The owning plugin.
     * @param heads The head resolver backed by the pass definitions.
     * @param successPoints The success point goal used to label ended passes.
     */
    public PassGuiService(Plugin plugin, PassHeadResolver heads, int successPoints) {
        this.plugin = plugin;
        this.heads = heads;
        this.successPoints = Math.max(1, successPoints);
    }

    /**
     * Resolves the player's active identity and opens the Available menu for it.
     * Runs the lookups asynchronously and opens the inventory on the player's
     * owning thread.
     * @param player The viewer.
     */
    public void open(Player player) {
        if (!MCPassProvider.hasDatabase() || !MCIdentityProvider.hasDatabase()) {
            player.sendMessage("§cThe pass system is still starting up. Try again shortly.");
            return;
        }
        UUID playerUuid = player.getUniqueId();
        MCIdentityProvider.instance.getActiveIdentity(playerUuid).thenAccept(optIdentity -> {
            if (optIdentity.isEmpty()) {
                message(player, "§cYou need an active identity before opening the pass menu.");
                return;
            }
            UUID identityUuid = optIdentity.get();
            MCPassProvider.instance.getPasses(identityUuid).thenAccept(all -> {
                List<MCPass> snapshot = new ArrayList<>(all);
                List<MCPass> available = filter(snapshot, Bucket.AVAILABLE);
                MCPass active = firstOrNull(filter(snapshot, Bucket.ACTIVE));
                Schedulers.runForEntity(player, () ->
                    openPage(player, PassGuiType.AVAILABLE, identityUuid, available, active, 0));
            });
        });
    }

    /**
     * Re-reads the identity's passes and opens the Unavailable (ended) menu.
     * Used by the Unavailable button on the Available menu, so it reuses the
     * identity already resolved rather than resolving it again.
     * @param player The viewer.
     * @param identityUuid The owning identity UUID.
     */
    public void openUnavailableFor(Player player, UUID identityUuid) {
        MCPassProvider.instance.getPasses(identityUuid).thenAccept(all -> {
            List<MCPass> ended = filter(new ArrayList<>(all), Bucket.ENDED);
            Schedulers.runForEntity(player, () ->
                openPage(player, PassGuiType.UNAVAILABLE, identityUuid, ended, null, 0));
        });
    }

    /**
     * Builds one page of a menu and opens it for the player. Must be called on
     * the player's owning thread.
     * @param player The viewer.
     * @param type The menu.
     * @param identityUuid The owning identity UUID.
     * @param passes The full snapshot of passes for the menu.
     * @param activePass The active pass shown in the control row, or null.
     * @param requestedPage The zero-based page to show.
     */
    public void openPage(Player player, PassGuiType type, UUID identityUuid,
                         List<MCPass> passes, MCPass activePass, int requestedPage) {
        int total = passes.size();
        int pageCount = Math.max(1, (int) Math.ceil(total / (double) CONTENT_SLOTS));
        int page = Math.max(0, Math.min(requestedPage, pageCount - 1));

        PassGuiHolder holder = new PassGuiHolder(type, identityUuid, passes, activePass, page);
        String title = "§8" + type.getTitle() + " - Page " + (page + 1);
        Inventory inventory = Bukkit.createInventory(holder, SIZE, title);
        holder.setInventory(inventory);

        // Content grid.
        int start = page * CONTENT_SLOTS;
        for (int slot = 0; slot < CONTENT_SLOTS; slot++) {
            int passIndex = start + slot;
            inventory.setItem(slot, passIndex < total ? renderPass(passes.get(passIndex), type) : filler());
        }

        // Control bar.
        for (int slot = CONTROL_BASE; slot < SIZE; slot++) {
            inventory.setItem(slot, filler());
        }
        if (page > 0) {
            inventory.setItem(PREV_SLOT, navButton("§aPrevious Page", "§7Go to page " + page));
        }
        if (page < pageCount - 1) {
            inventory.setItem(NEXT_SLOT, navButton("§aNext Page", "§7Go to page " + (page + 2)));
        }
        if (type == PassGuiType.AVAILABLE) {
            inventory.setItem(ACTIVE_SLOT, activePassItem(activePass));
            inventory.setItem(UNAVAILABLE_SLOT, unavailableButton());
        }

        // Empty-state hint in the middle of the content grid.
        if (total == 0) {
            inventory.setItem(CONTENT_SLOTS / 2, emptyItem(type));
        }

        player.openInventory(inventory);
    }

    /**
     * Reports the control action for a clicked slot.
     * @param holder The menu holder.
     * @param slot The clicked raw slot.
     * @return The action, or {@link Action#NONE} for a content or filler slot.
     */
    public Action actionAt(PassGuiHolder holder, int slot) {
        int total = holder.getPasses().size();
        int pageCount = Math.max(1, (int) Math.ceil(total / (double) CONTENT_SLOTS));
        if (slot == PREV_SLOT && holder.getPage() > 0) {
            return Action.PREVIOUS;
        }
        if (slot == NEXT_SLOT && holder.getPage() < pageCount - 1) {
            return Action.NEXT;
        }
        if (holder.getType() == PassGuiType.AVAILABLE && slot == UNAVAILABLE_SLOT) {
            return Action.OPEN_UNAVAILABLE;
        }
        return Action.NONE;
    }

    /**
     * Control actions produced by a click on a menu.
     */
    public enum Action {
        /** No action for this slot (content, filler, or the active pass). */
        NONE,
        /** Turn to the previous page. */
        PREVIOUS,
        /** Turn to the next page. */
        NEXT,
        /** Open the Unavailable menu. */
        OPEN_UNAVAILABLE
    }

    // --- Rendering ---

    /**
     * The three logical buckets a pass falls into for the two menus.
     */
    private enum Bucket {
        /** The single active, non-ended pass. */
        ACTIVE,
        /** Inactive, non-ended passes. */
        AVAILABLE,
        /** Passes whose expiry is in the past. */
        ENDED
    }

    /**
     * Filters all owned passes down to a bucket. A pass whose expiry is in the
     * past is always ended; among the rest, the active pass is ACTIVE and the
     * others are AVAILABLE.
     * @param all Every pass the identity owns.
     * @param bucket The bucket to keep.
     * @return The passes in that bucket.
     */
    private List<MCPass> filter(List<MCPass> all, Bucket bucket) {
        Instant now = Instant.now();
        List<MCPass> result = new ArrayList<>();
        for (MCPass pass : all) {
            boolean ended = pass.getTimeEnd() != null && pass.getTimeEnd().isBefore(now);
            boolean matches = switch (bucket) {
                case ENDED -> ended;
                case ACTIVE -> !ended && pass.isActive();
                case AVAILABLE -> !ended && !pass.isActive();
            };
            if (matches) {
                result.add(pass);
            }
        }
        return result;
    }

    /**
     * Returns the first element of a list, or null when it is empty.
     * @param list The list.
     * @return The first element, or null.
     */
    private static MCPass firstOrNull(List<MCPass> list) {
        return list.isEmpty() ? null : list.get(0);
    }

    /**
     * Builds the display item for a pass in the content grid, with
     * menu-appropriate lore.
     * @param pass The pass.
     * @param type The menu being rendered.
     * @return The rendered item.
     */
    private ItemStack renderPass(MCPass pass, PassGuiType type) {
        String name = "§b" + capitalize(pass.getMcpassId());
        List<String> lore = new ArrayList<>();
        if (type == PassGuiType.AVAILABLE) {
            lore.add("§7Status: §eInactive");
            lore.add("§7Points: §f" + pass.getPoints());
            lore.add("§8Activate with its pass head");
        } else {
            boolean succeeded = pass.getPoints() >= successPoints;
            lore.add("§7Final status: " + (succeeded ? "§aSucceeded" : "§cExpired"));
            lore.add("§7Points: §f" + pass.getPoints() + " §8/ " + successPoints);
            lore.add("§7Ended: §f" + (pass.getTimeEnd() == null ? "unknown" : pass.getTimeEnd().toString()));
        }
        return heads.resolve(pass.getMcpassId(), name, lore);
    }

    /**
     * Builds the active pass item shown in the control row of the Available menu,
     * or a placeholder when there is no active pass.
     * @param active The active pass, or null.
     * @return The rendered item.
     */
    private ItemStack activePassItem(MCPass active) {
        if (active == null) {
            ItemStack book = new ItemStack(Material.BOOK);
            ItemMeta meta = book.getItemMeta();
            if (meta != null) {
                meta.setDisplayName("§7No active pass");
                meta.setLore(List.of("§8Activate one with its pass head"));
                book.setItemMeta(meta);
            }
            return book;
        }
        List<String> lore = new ArrayList<>();
        lore.add("§7Status: §aActive");
        lore.add("§7Points: §f" + active.getPoints());
        lore.add("§7Progress: §f" + progressPercent(active.getPoints()) + "%");
        lore.add("§7Time left: §f" + remaining(active.getTimeEnd()));
        return heads.resolve(active.getMcpassId(), "§aActive: §b" + capitalize(active.getMcpassId()), lore);
    }

    /**
     * Builds the button that opens the Unavailable menu.
     * @return The button item.
     */
    private static ItemStack unavailableButton() {
        ItemStack chest = new ItemStack(Material.CHEST);
        ItemMeta meta = chest.getItemMeta();
        if (meta != null) {
            meta.setDisplayName("§eUnavailable Passes");
            meta.setLore(List.of("§7View ended passes —", "§7succeeded or expired"));
            chest.setItemMeta(meta);
        }
        return chest;
    }

    /**
     * Builds a black stained glass pane filler with a fully hidden tooltip.
     * @return The filler item.
     */
    private static ItemStack filler() {
        return GuiItems.filler();
    }

    /**
     * Builds a navigation button.
     * @param name The button name.
     * @param lore A single lore line.
     * @return The button item.
     */
    private static ItemStack navButton(String name, String lore) {
        ItemStack arrow = new ItemStack(Material.ARROW);
        ItemMeta meta = arrow.getItemMeta();
        if (meta != null) {
            meta.setDisplayName(name);
            meta.setLore(List.of(lore));
            arrow.setItemMeta(meta);
        }
        return arrow;
    }

    /**
     * Builds the empty-state hint item for a menu.
     * @param type The menu.
     * @return The hint item.
     */
    private static ItemStack emptyItem(PassGuiType type) {
        ItemStack book = new ItemStack(Material.BOOK);
        ItemMeta meta = book.getItemMeta();
        if (meta != null) {
            meta.setDisplayName(type == PassGuiType.AVAILABLE
                ? "§7You have no available passes."
                : "§7You have no unavailable passes.");
            book.setItemMeta(meta);
        }
        return book;
    }

    // --- Small helpers ---

    /**
     * Converts points into a 0–100 progress percentage toward the success goal.
     * @param points The current points.
     * @return The clamped percentage.
     */
    private int progressPercent(int points) {
        return Math.max(0, Math.min(100, (int) Math.round(points * 100.0 / successPoints)));
    }

    /**
     * Formats the time remaining until an instant.
     * @param end The expiry instant, or null for no expiry.
     * @return A human-readable remaining time.
     */
    private static String remaining(Instant end) {
        if (end == null) {
            return "No expiry";
        }
        Duration left = Duration.between(Instant.now(), end);
        if (left.isNegative() || left.isZero()) {
            return "Ended";
        }
        long days = left.toDays();
        long hours = left.toHoursPart();
        long minutes = left.toMinutesPart();
        StringBuilder sb = new StringBuilder();
        if (days > 0) {
            sb.append(days).append("d ");
        }
        if (days > 0 || hours > 0) {
            sb.append(hours).append("h ");
        }
        sb.append(minutes).append("m");
        return sb.toString();
    }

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
