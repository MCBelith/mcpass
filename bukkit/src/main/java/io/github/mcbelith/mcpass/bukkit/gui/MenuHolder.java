package io.github.mcbelith.mcpass.bukkit.gui;

import org.bukkit.Bukkit;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;

/**
 * Marks an inventory as one of MCPass's menus and holds what it shows.
 */
abstract class MenuHolder implements InventoryHolder {

    private Inventory inventory;

    /**
     * Creates the inventory of this menu.
     * @param title The title.
     * @return The empty inventory.
     */
    final Inventory createInventory(String title) {
        inventory = Bukkit.createInventory(this, MenuLayout.SIZE, title);
        return inventory;
    }

    @Override
    public final Inventory getInventory() {
        return inventory;
    }
}
