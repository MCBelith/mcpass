package io.github.mcbelith.mcpass.bukkit.listeners;

import io.github.mcbelith.mcpass.bukkit.gui.PassEditorHolder;
import io.github.mcbelith.mcpass.bukkit.gui.PassItemEditor;
import io.github.mcbelith.mcpass.bukkit.gui.PassSelectionHolder;
import io.github.mcbelith.mcpass.bukkit.gui.PassSelectionMenu;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.InventoryHolder;

/**
 * Keeps the pass selection and the editor read-only outside its rewards, and passes
 * clicks in them on.
 */
public final class PassEditorListener implements Listener {

    private final PassSelectionMenu selection;
    private final PassItemEditor editor;

    /**
     * Creates the listener.
     * @param selection The menu that picks a pass.
     * @param editor The item editor.
     */
    public PassEditorListener(PassSelectionMenu selection, PassItemEditor editor) {
        this.selection = selection;
        this.editor = editor;
    }

    /**
     * Handles a click in one of the two menus.
     * @param event The click.
     */
    @EventHandler
    public void onClick(InventoryClickEvent event) {
        InventoryHolder holder = event.getInventory().getHolder();
        boolean inMenu = event.getClickedInventory() == event.getView().getTopInventory();
        int slot = event.getRawSlot();
        if (holder instanceof PassSelectionHolder page) {
            event.setCancelled(true);
            if (inMenu && event.getWhoClicked() instanceof Player player) {
                selection.click(player, page, slot).ifPresent(passId -> editor.open(player, passId, 1));
            }
        } else if (holder instanceof PassEditorHolder page && inMenu) {
            if (!editor.isControlSlot(slot)) {
                if (editor.replacePlaceholder(event.getView(), slot)) {
                    event.setCancelled(true);
                }
                return;
            }
            event.setCancelled(true);
            if (event.getWhoClicked() instanceof Player player) {
                editor.clickControl(player, page, slot, event.getCursor());
            }
        }
    }

    /**
     * Tells the editor an operator left a page. Turning a page closes it too.
     * @param event The close.
     */
    @EventHandler
    public void onClose(InventoryCloseEvent event) {
        if (event.getInventory().getHolder() instanceof PassEditorHolder page) {
            editor.release(page);
        }
    }

    /**
     * Refuses a drag in the pass selection or over the editor's control bar.
     * @param event The drag.
     */
    @EventHandler
    public void onDrag(InventoryDragEvent event) {
        InventoryHolder holder = event.getInventory().getHolder();
        if (holder instanceof PassSelectionHolder || holder instanceof PassEditorHolder
                && event.getRawSlots().stream().anyMatch(editor::isControlSlot)) {
            event.setCancelled(true);
        }
    }
}
