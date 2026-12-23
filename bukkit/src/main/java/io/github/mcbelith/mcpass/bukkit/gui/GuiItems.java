package io.github.mcbelith.mcpass.bukkit.gui;

import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.List;
import java.util.Locale;

/**
 * The items and labels every menu shares.
 */
final class GuiItems {

    private GuiItems() {
    }

    /**
     * Builds the placeholder for an unused slot: a black pane without a tooltip.
     * @return The item.
     */
    static ItemStack filler() {
        ItemStack pane = new ItemStack(Material.BLACK_STAINED_GLASS_PANE);
        ItemMeta meta = pane.getItemMeta();
        if (meta != null) {
            meta.setHideTooltip(true);
            pane.setItemMeta(meta);
        }
        return pane;
    }

    /**
     * Builds a labelled item.
     * @param material The material.
     * @param name The display name.
     * @param lore The lore lines, possibly none.
     * @return The item.
     */
    static ItemStack button(Material material, String name, List<String> lore) {
        ItemStack item = new ItemStack(material);
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.setDisplayName(name);
            meta.setLore(lore);
            item.setItemMeta(meta);
        }
        return item;
    }

    /**
     * Writes a pass id as a title.
     * @param passId The pass id.
     * @return The id with its first letter in upper case.
     */
    static String title(String passId) {
        return passId.isEmpty() ? "" : passId.substring(0, 1).toUpperCase(Locale.ROOT) + passId.substring(1);
    }
}
