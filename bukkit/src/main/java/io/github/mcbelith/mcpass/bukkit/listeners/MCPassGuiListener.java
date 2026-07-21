package io.github.mcbelith.mcpass.bukkit.listeners;

import io.github.mcbelith.mcpass.bukkit.gui.PassGuiHolder;
import io.github.mcbelith.mcpass.bukkit.gui.PassGuiService;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.InventoryHolder;

/**
 * Handles clicks inside the pass menus.
 *
 * <p>The menus are read-only, so every click and drag is cancelled to keep items
 * from being taken. Clicks on the control row turn the page by rebuilding it from
 * the snapshot the {@link PassGuiHolder} carries, or open the Unavailable menu —
 * no other slot does anything, since passes are activated only by their item.</p>
 */
public class MCPassGuiListener implements Listener {

    /**
     * The service used to rebuild pages on navigation.
     */
    private final PassGuiService guiService;

    /**
     * Creates the listener.
     * @param guiService The GUI service.
     */
    public MCPassGuiListener(PassGuiService guiService) {
        this.guiService = guiService;
    }

    /**
     * Cancels item movement in a pass menu and applies pagination navigation.
     * @param event The click event.
     */
    @EventHandler
    public void onClick(InventoryClickEvent event) {
        InventoryHolder holder = event.getInventory().getHolder();
        if (!(holder instanceof PassGuiHolder passHolder)) {
            return;
        }
        event.setCancelled(true); // read-only menu

        if (event.getClickedInventory() != event.getView().getTopInventory()) {
            return; // click landed in the player's own inventory
        }
        if (!(event.getWhoClicked() instanceof Player player)) {
            return;
        }

        switch (guiService.actionAt(passHolder, event.getRawSlot())) {
            case PREVIOUS -> guiService.openPage(player, passHolder.getType(),
                passHolder.getIdentityUuid(), passHolder.getPasses(), passHolder.getActivePass(),
                passHolder.getPage() - 1);
            case NEXT -> guiService.openPage(player, passHolder.getType(),
                passHolder.getIdentityUuid(), passHolder.getPasses(), passHolder.getActivePass(),
                passHolder.getPage() + 1);
            case OPEN_UNAVAILABLE -> guiService.openUnavailableFor(player, passHolder.getIdentityUuid());
            case NONE -> {
                // A content, filler, or active-pass slot: nothing to do beyond the cancel.
            }
        }
    }

    /**
     * Cancels dragging inside a pass menu.
     * @param event The drag event.
     */
    @EventHandler
    public void onDrag(InventoryDragEvent event) {
        if (event.getInventory().getHolder() instanceof PassGuiHolder) {
            event.setCancelled(true);
        }
    }
}
