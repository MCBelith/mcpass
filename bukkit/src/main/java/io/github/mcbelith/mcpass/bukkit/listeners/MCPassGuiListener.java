package io.github.mcbelith.mcpass.bukkit.listeners;

import io.github.mcbelith.mcpass.bukkit.gui.PassGuiHolder;
import io.github.mcbelith.mcpass.bukkit.gui.PassGuiService;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;

/**
 * Keeps the pass menus read-only and passes clicks in them on.
 */
public final class MCPassGuiListener implements Listener {

    private final PassGuiService menu;

    /**
     * Creates the listener.
     * @param menu The pass menu.
     */
    public MCPassGuiListener(PassGuiService menu) {
        this.menu = menu;
    }

    /**
     * Handles a click in a pass menu.
     * @param event The click.
     */
    @EventHandler
    public void onClick(InventoryClickEvent event) {
        if (event.getInventory().getHolder() instanceof PassGuiHolder holder) {
            event.setCancelled(true);
            if (event.getClickedInventory() == event.getView().getTopInventory()
                    && event.getWhoClicked() instanceof Player player) {
                menu.click(player, holder, event.getRawSlot());
            }
        }
    }

    /**
     * Refuses a drag in a pass menu.
     * @param event The drag.
     */
    @EventHandler
    public void onDrag(InventoryDragEvent event) {
        if (event.getInventory().getHolder() instanceof PassGuiHolder) {
            event.setCancelled(true);
        }
    }
}
