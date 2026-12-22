package io.github.mcbelith.mcpass.bukkit.gui;

import org.bukkit.Material;
import org.bukkit.inventory.Inventory;

import java.util.List;
import java.util.OptionalInt;

/**
 * The layout every menu shares: five rows of content above a control bar with
 * the page arrows around its centre.
 */
final class MenuLayout {

    /** The slots of a menu. */
    static final int SIZE = 54;

    /** The slots of the content rows, and so the first slot of the control bar. */
    static final int CONTENT_SLOTS = SIZE - 9;

    /** The arrow to the previous page. */
    static final int PREV_SLOT = CONTENT_SLOTS + 3;

    /** The centre of the control bar. */
    static final int CENTER_SLOT = CONTENT_SLOTS + 4;

    /** The arrow to the next page. */
    static final int NEXT_SLOT = CONTENT_SLOTS + 5;

    private MenuLayout() {
    }

    /**
     * Moves a page number into the pages a list fills.
     * @param page The zero-based page.
     * @param entries The number of entries in the list.
     * @return The nearest page that exists.
     */
    static int clamp(int page, int entries) {
        return Math.max(0, Math.min(page, lastPage(entries)));
    }

    /**
     * Fills the control bar, with an arrow for each page there is to turn to.
     * @param inventory The menu.
     * @param page The zero-based page shown.
     * @param entries The number of entries in the list.
     */
    static void setControls(Inventory inventory, int page, int entries) {
        fill(inventory, CONTENT_SLOTS, SIZE);
        if (page > 0) {
            inventory.setItem(PREV_SLOT, GuiItems.button(Material.ARROW, "§aPrevious Page",
                List.of("§7Go to page " + page)));
        }
        if (page < lastPage(entries)) {
            inventory.setItem(NEXT_SLOT, GuiItems.button(Material.ARROW, "§aNext Page",
                List.of("§7Go to page " + (page + 2))));
        }
    }

    /**
     * Finds the page a click turns to.
     * @param slot The clicked slot.
     * @param page The zero-based page shown.
     * @param entries The number of entries in the list.
     * @return The page, empty when the slot holds no arrow.
     */
    static OptionalInt pageTurn(int slot, int page, int entries) {
        if (slot == PREV_SLOT && page > 0) {
            return OptionalInt.of(page - 1);
        }
        return slot == NEXT_SLOT && page < lastPage(entries) ? OptionalInt.of(page + 1) : OptionalInt.empty();
    }

    /**
     * Fills slots with the placeholder pane.
     * @param inventory The menu.
     * @param from The first slot.
     * @param to The slot after the last.
     */
    static void fill(Inventory inventory, int from, int to) {
        for (int slot = from; slot < to; slot++) {
            inventory.setItem(slot, GuiItems.filler());
        }
    }

    private static int lastPage(int entries) {
        return Math.max(0, (entries - 1) / CONTENT_SLOTS);
    }
}
