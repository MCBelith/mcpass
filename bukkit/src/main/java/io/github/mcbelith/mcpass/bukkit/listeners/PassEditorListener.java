package io.github.mcbelith.mcpass.bukkit.listeners;

import io.github.mcbelith.mcpass.bukkit.gui.GuiItems;
import io.github.mcbelith.mcpass.bukkit.gui.PassEditorHolder;
import io.github.mcbelith.mcpass.bukkit.gui.PassEditorService;
import io.github.mcbelith.mcpass.bukkit.gui.PassSelectionHolder;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;

/**
 * Handles clicks and drags inside the pass editor menus.
 *
 * <p>The selection menu is read-only: every click is cancelled, and a click on a
 * pass opens its item editor while a click on the navigation row turns the page.
 * The editor's content canvas (the top five rows) is left editable so items can
 * be placed in any slot, while the control bar is cancelled and drives Save and
 * page navigation. Drags that would touch the control bar are cancelled so the
 * buttons can never be moved.</p>
 */
public class PassEditorListener implements Listener {

    /**
     * The service used to build pages, save, and read slot semantics.
     */
    private final PassEditorService editorService;

    /**
     * Creates the listener.
     * @param editorService The editor service.
     */
    public PassEditorListener(PassEditorService editorService) {
        this.editorService = editorService;
    }

    /**
     * Routes a click to the selection or editor handling.
     * @param event The click event.
     */
    @EventHandler
    public void onClick(InventoryClickEvent event) {
        InventoryHolder holder = event.getInventory().getHolder();
        if (holder instanceof PassSelectionHolder selectionHolder) {
            handleSelectionClick(event, selectionHolder);
        } else if (holder instanceof PassEditorHolder editorHolder) {
            handleEditorClick(event, editorHolder);
        }
    }

    /**
     * Releases an editor page's in-memory hold when its inventory closes, which
     * starts the page's eviction countdown once no operator is left on it.
     * Changing page also fires this, because opening the next page closes the
     * current one first.
     * @param event The close event.
     */
    @EventHandler
    public void onClose(InventoryCloseEvent event) {
        if (event.getInventory().getHolder() instanceof PassEditorHolder editorHolder) {
            editorService.releasePage(editorHolder.getPassId(), editorHolder.getPage());
        }
    }

    /**
     * Handles a click in the read-only selection menu.
     * @param event The click event.
     * @param holder The selection holder.
     */
    private void handleSelectionClick(InventoryClickEvent event, PassSelectionHolder holder) {
        event.setCancelled(true); // read-only menu
        if (event.getClickedInventory() != event.getView().getTopInventory()) {
            return; // click landed in the player's own inventory
        }
        if (!(event.getWhoClicked() instanceof Player player)) {
            return;
        }
        int rawSlot = event.getRawSlot();

        String passId = editorService.selectedPassAt(holder, rawSlot);
        if (passId != null) {
            editorService.openEditor(player, passId, 1);
            return;
        }
        switch (editorService.selectionNavAt(holder, rawSlot)) {
            case PREVIOUS -> editorService.openSelectionPage(player, holder.getPassIds(), holder.getPage() - 1);
            case NEXT -> editorService.openSelectionPage(player, holder.getPassIds(), holder.getPage() + 1);
            case NONE -> {
                // A filler slot: nothing to do beyond the cancel above.
            }
        }
    }

    /**
     * Handles a click in the item editor, keeping the content canvas editable and
     * driving the control bar.
     * @param event The click event.
     * @param holder The editor holder.
     */
    private void handleEditorClick(InventoryClickEvent event, PassEditorHolder holder) {
        boolean topClicked = event.getClickedInventory() == event.getView().getTopInventory();
        if (!topClicked) {
            return; // clicks in the player's own inventory stay fully interactive
        }
        int rawSlot = event.getRawSlot();

        if (editorService.isControlSlot(rawSlot)) {
            event.setCancelled(true);
            if (!(event.getWhoClicked() instanceof Player player)) {
                return;
            }
            switch (editorService.editorActionAt(holder, rawSlot)) {
                case SAVE -> editorService.save(player, holder, event.getView().getTopInventory());
                case SET_HEAD -> editorService.setHeadFromItem(player, holder, event.getCursor());
                case PREVIOUS -> editorService.openEditor(player, holder.getPassId(), holder.getPage() - 1);
                case NEXT -> editorService.openEditor(player, holder.getPassId(), holder.getPage() + 1);
                case NONE -> {
                    // A filler slot in the control bar: nothing to do.
                }
            }
            return;
        }

        // Content canvas: a filler is only a placeholder, so a click on one is
        // cancelled — an empty hand cannot pick it up, and a held item cleanly
        // replaces it without leaving the operator holding a pane. Real items in
        // the canvas keep the default click behaviour so they can be rearranged.
        ItemStack current = event.getCurrentItem();
        if (current != null && GuiItems.filler().isSimilar(current)) {
            event.setCancelled(true);
            ItemStack cursor = event.getCursor();
            if (cursor != null && cursor.getType() != Material.AIR) {
                event.getView().getTopInventory().setItem(rawSlot, cursor.clone());
                event.getView().setCursor(null);
            }
        }
    }

    /**
     * Cancels drags in the selection menu entirely, and in the editor only when
     * the drag would touch the control bar.
     * @param event The drag event.
     */
    @EventHandler
    public void onDrag(InventoryDragEvent event) {
        InventoryHolder holder = event.getInventory().getHolder();
        if (holder instanceof PassSelectionHolder) {
            event.setCancelled(true);
            return;
        }
        if (holder instanceof PassEditorHolder) {
            Inventory top = event.getView().getTopInventory();
            for (int rawSlot : event.getRawSlots()) {
                if (rawSlot < top.getSize() && editorService.isControlSlot(rawSlot)) {
                    event.setCancelled(true);
                    return;
                }
            }
        }
    }
}
