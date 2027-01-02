package io.github.mcbelith.mcpass.bukkit.listeners;

import io.github.mcbelith.mcpass.bukkit.gui.PassGuiHolder;
import io.github.mcbelith.mcpass.bukkit.gui.PassGuiService;
import io.github.mcbelith.mcpass.bukkit.gui.RewardMenu;
import io.github.mcbelith.mcpass.bukkit.gui.RewardMenuHolder;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.InventoryHolder;

/**
 * Keeps the pass menus read-only and passes clicks in them on.
 */
public final class MCPassGuiListener implements Listener {

    private final PassGuiService menu;
    private final RewardMenu rewards;

    /**
     * Creates the listener.
     * @param menu The pass menu.
     * @param rewards The rewards of a pass.
     */
    public MCPassGuiListener(PassGuiService menu, RewardMenu rewards) {
        this.menu = menu;
        this.rewards = rewards;
    }

    /**
     * Handles a click in a pass menu.
     * @param event The click.
     */
    @EventHandler
    public void onClick(InventoryClickEvent event) {
        InventoryHolder holder = event.getInventory().getHolder();
        if (!isPassMenu(holder)) {
            return;
        }
        event.setCancelled(true);
        if (event.getClickedInventory() != event.getView().getTopInventory()
                || !(event.getWhoClicked() instanceof Player player)) {
            return;
        }
        if (holder instanceof PassGuiHolder page) {
            menu.click(player, page, event.getRawSlot());
        } else if (holder instanceof RewardMenuHolder page) {
            rewards.click(player, page, event.getRawSlot());
        }
    }

    /**
     * Refuses a drag in a pass menu.
     * @param event The drag.
     */
    @EventHandler
    public void onDrag(InventoryDragEvent event) {
        if (isPassMenu(event.getInventory().getHolder())) {
            event.setCancelled(true);
        }
    }

    private static boolean isPassMenu(InventoryHolder holder) {
        return holder instanceof PassGuiHolder || holder instanceof RewardMenuHolder;
    }
}
