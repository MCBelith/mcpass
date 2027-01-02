package io.github.mcbelith.mcpass.bukkit.reward;

import org.bukkit.ChatColor;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

/** Names items for people. */
final class ItemText {

    private ItemText() {
    }

    /** {@return an item such as {@code 5x gold block} or {@code 1x Excalibur (diamond sword)}} */
    static String of(ItemStack item) {
        String type = item.getType().getKey().getKey().replace('_', ' ');
        ItemMeta meta = item.hasItemMeta() ? item.getItemMeta() : null;
        String name = meta != null && meta.hasDisplayName() ? ChatColor.stripColor(meta.getDisplayName()) : "";
        return item.getAmount() + "x " + (name.isBlank() ? type : name + " (" + type + ")");
    }
}
