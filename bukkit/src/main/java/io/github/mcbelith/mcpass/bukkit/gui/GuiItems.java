package io.github.mcbelith.mcpass.bukkit.gui;

import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.List;

/**
 * Shared factory for the decorative and control items used by the pass menus.
 *
 * <p>Keeps the black stained glass filler and the labelled control buttons in
 * one place so the selection and editor menus render them identically.</p>
 */
public final class GuiItems {

    private GuiItems() {
    }

    /**
     * Builds a black stained glass pane filler with a fully hidden tooltip, used
     * for every unused/decorative slot.
     * @return The filler item.
     */
    public static ItemStack filler() {
        ItemStack pane = new ItemStack(Material.BLACK_STAINED_GLASS_PANE);
        ItemMeta meta = pane.getItemMeta();
        if (meta != null) {
            meta.setHideTooltip(true);
            pane.setItemMeta(meta);
        }
        return pane;
    }

    /**
     * Builds a labelled control button of the given material.
     * @param material The button material.
     * @param name The display name.
     * @param lore The lore lines.
     * @return The button item.
     */
    public static ItemStack button(Material material, String name, List<String> lore) {
        ItemStack item = new ItemStack(material);
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.setDisplayName(name);
            meta.setLore(lore);
            item.setItemMeta(meta);
        }
        return item;
    }
}
