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
 * Builds and opens the pass menus.
 *
 * <p>Inventory size scales with the number of passes to show: nine items per
 * content row (1–9 items fill one row, 10–18 fill two, and so on). When the
 * passes exceed a single 54-slot page the menu paginates — the bottom row is
 * reserved for the Previous/Next navigation controls and a page indicator, and
 * every empty slot is filled with a tooltip-less black stained glass pane.</p>
 */
public final class PassGuiService {

    /**
     * Slots per inventory row.
     */
    private static final int ROW = 9;

    /**
     * Maximum inventory rows Bukkit allows.
     */
    private static final int MAX_ROWS = 6;

    /**
     * Maximum inventory slots (six rows).
     */
    private static final int MAX_SLOTS = MAX_ROWS * ROW;

    /**
     * Content slots on a paginated page: the top five rows, leaving the bottom
     * row for navigation.
     */
    private static final int PAGINATED_CONTENT_SLOTS = (MAX_ROWS - 1) * ROW;

    /**
     * The owning plugin.
     */
    private final Plugin plugin;

    /**
     * The parsed pass texture configuration.
     */
    private final PassTextureConfig textures;

    /**
     * Points required for an ended pass to count as "Succeeded".
     */
    private final int successPoints;

    /**
     * Creates the service.
     * @param plugin The owning plugin.
     * @param textures The parsed texture configuration.
     * @param successPoints The success point goal used to label ended passes.
     */
    public PassGuiService(Plugin plugin, PassTextureConfig textures, int successPoints) {
        this.plugin = plugin;
        this.textures = textures;
        this.successPoints = Math.max(1, successPoints);
    }

    /**
     * Resolves the player's active identity and opens the requested tier for it.
     * Runs the lookups asynchronously and opens the inventory on the player's
     * owning thread.
     * @param player The viewer.
     * @param type The tier to open.
     */
    public void open(Player player, PassGuiType type) {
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
                List<MCPass> tierList = filterTier(new ArrayList<>(all), type);
                Schedulers.runForEntity(player, () -> openPage(player, type, identityUuid, tierList, 0));
            });
        });
    }

    /**
     * Builds one page of a tier and opens it for the player. Must be called on
     * the player's owning thread.
     * @param player The viewer.
     * @param type The tier.
     * @param identityUuid The owning identity UUID.
     * @param passes The full snapshot of passes for the tier.
     * @param requestedPage The zero-based page to show.
     */
    public void openPage(Player player, PassGuiType type, UUID identityUuid, List<MCPass> passes, int requestedPage) {
        int total = passes.size();
        boolean paginated = total > MAX_SLOTS;

        int size;
        int contentSlots;
        int pageCount;
        if (!paginated) {
            int rows = Math.min(MAX_ROWS, Math.max(1, (int) Math.ceil(total / (double) ROW)));
            size = rows * ROW;
            contentSlots = size;
            pageCount = 1;
        } else {
            size = MAX_SLOTS;
            contentSlots = PAGINATED_CONTENT_SLOTS;
            pageCount = (int) Math.ceil(total / (double) contentSlots);
        }

        int page = Math.max(0, Math.min(requestedPage, pageCount - 1));

        PassGuiHolder holder = new PassGuiHolder(type, identityUuid, passes, page);
        String title = "§8" + type.getTitle() + (paginated ? " §7(" + (page + 1) + "/" + pageCount + ")" : "");
        Inventory inventory = Bukkit.createInventory(holder, size, title);
        holder.setInventory(inventory);

        // Content slots.
        int start = page * contentSlots;
        for (int slot = 0; slot < contentSlots; slot++) {
            int passIndex = start + slot;
            if (passIndex < total) {
                inventory.setItem(slot, renderPass(passes.get(passIndex), type));
            } else {
                inventory.setItem(slot, filler());
            }
        }

        // Navigation row (paginated only).
        if (paginated) {
            int base = size - ROW;
            for (int slot = base; slot < size; slot++) {
                inventory.setItem(slot, filler());
            }
            if (page > 0) {
                inventory.setItem(base, navButton("§aPrevious Page", "§7Go to page " + page));
            }
            inventory.setItem(base + 4, pageIndicator(page + 1, pageCount));
            if (page < pageCount - 1) {
                inventory.setItem(base + ROW - 1, navButton("§aNext Page", "§7Go to page " + (page + 2)));
            }
        }

        // Empty-state hint.
        if (total == 0) {
            inventory.setItem(size >= 5 ? 4 : 0, emptyItem(type));
        }

        player.openInventory(inventory);
    }

    /**
     * Reports whether a slot on a rendered page is a navigation control (part of
     * the reserved bottom row on a paginated page).
     * @param holder The menu holder.
     * @param slot The clicked slot.
     * @return The navigation action, or {@link Nav#NONE} for a non-nav slot.
     */
    public Nav navAt(PassGuiHolder holder, int slot) {
        int total = holder.getPasses().size();
        if (total <= MAX_SLOTS) {
            return Nav.NONE; // single page: no navigation row
        }
        int size = MAX_SLOTS;
        int base = size - ROW;
        if (slot == base && holder.getPage() > 0) {
            return Nav.PREVIOUS;
        }
        int pageCount = (int) Math.ceil(total / (double) PAGINATED_CONTENT_SLOTS);
        if (slot == base + ROW - 1 && holder.getPage() < pageCount - 1) {
            return Nav.NEXT;
        }
        return Nav.NONE;
    }

    /**
     * Navigation actions produced by a click on the reserved bottom row.
     */
    public enum Nav {
        /** No navigation for this slot. */
        NONE,
        /** Turn to the previous page. */
        PREVIOUS,
        /** Turn to the next page. */
        NEXT
    }

    // --- Rendering ---

    /**
     * Partitions all owned passes down to the ones belonging to a tier. A pass
     * whose expiry is in the past is always "ended"; among the rest, the active
     * pass is the single ACTIVE entry and the others are AVAILABLE.
     * @param all Every pass the identity owns.
     * @param type The tier to keep.
     * @return The passes in that tier.
     */
    private List<MCPass> filterTier(List<MCPass> all, PassGuiType type) {
        Instant now = Instant.now();
        List<MCPass> result = new ArrayList<>();
        for (MCPass pass : all) {
            boolean ended = pass.getTimeEnd() != null && pass.getTimeEnd().isBefore(now);
            boolean matches = switch (type) {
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
     * Builds the display item for a pass, with tier-appropriate lore.
     * @param pass The pass.
     * @param type The tier being rendered.
     * @return The rendered item.
     */
    private ItemStack renderPass(MCPass pass, PassGuiType type) {
        String name = "§b" + capitalize(pass.getMcpassId());
        List<String> lore = new ArrayList<>();
        switch (type) {
            case ACTIVE -> {
                lore.add("§7Status: §aActive");
                lore.add("§7Points: §f" + pass.getPoints());
                lore.add("§7Progress: §f" + progressPercent(pass.getPoints()) + "%");
                lore.add("§7Time left: §f" + remaining(pass.getTimeEnd()));
            }
            case AVAILABLE -> {
                lore.add("§7Status: §eInactive");
                lore.add("§7Points: §f" + pass.getPoints());
                lore.add("§8Activate with a pass head or /mcpass activate " + pass.getMcpassId());
            }
            case ENDED -> {
                boolean succeeded = pass.getPoints() >= successPoints;
                lore.add("§7Final status: " + (succeeded ? "§aSucceeded" : "§cExpired"));
                lore.add("§7Points: §f" + pass.getPoints() + " §8/ " + successPoints);
                lore.add("§7Ended: §f" + (pass.getTimeEnd() == null ? "unknown" : pass.getTimeEnd().toString()));
            }
        }
        return textures.resolve(plugin, pass.getMcpassId(), name, lore);
    }

    /**
     * Builds a black stained glass pane filler with a fully hidden tooltip.
     * @return The filler item.
     */
    private static ItemStack filler() {
        ItemStack pane = new ItemStack(Material.BLACK_STAINED_GLASS_PANE);
        ItemMeta meta = pane.getItemMeta();
        if (meta != null) {
            meta.setHideTooltip(true);
            pane.setItemMeta(meta);
        }
        return pane;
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
     * Builds the page indicator shown in the middle of the navigation row.
     * @param page The one-based current page.
     * @param pageCount The total page count.
     * @return The indicator item.
     */
    private static ItemStack pageIndicator(int page, int pageCount) {
        ItemStack paper = new ItemStack(Material.PAPER);
        ItemMeta meta = paper.getItemMeta();
        if (meta != null) {
            meta.setDisplayName("§fPage §b" + page + " §7/ §b" + pageCount);
            paper.setItemMeta(meta);
        }
        return paper;
    }

    /**
     * Builds the empty-state hint item for a tier.
     * @param type The tier.
     * @return The hint item.
     */
    private static ItemStack emptyItem(PassGuiType type) {
        ItemStack book = new ItemStack(Material.BOOK);
        ItemMeta meta = book.getItemMeta();
        if (meta != null) {
            String text = switch (type) {
                case ACTIVE -> "§7You have no active pass.";
                case AVAILABLE -> "§7You have no available passes.";
                case ENDED -> "§7You have no ended passes.";
            };
            meta.setDisplayName(text);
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
