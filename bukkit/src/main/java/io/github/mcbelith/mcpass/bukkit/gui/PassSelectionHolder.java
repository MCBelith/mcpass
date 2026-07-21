package io.github.mcbelith.mcpass.bukkit.gui;

import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;

import java.util.List;

/**
 * {@link InventoryHolder} that marks an inventory as the editor's pass selection
 * menu and carries the paginated snapshot of pass ids it lists.
 *
 * <p>Because the holder keeps the full ordered list of pass ids, the click
 * listener can map a clicked content slot back to a pass id and turn pages
 * without touching the database again.</p>
 */
public class PassSelectionHolder implements InventoryHolder {

    /**
     * The full, ordered snapshot of pass ids to choose from.
     */
    private final List<String> passIds;

    /**
     * The zero-based page index currently displayed.
     */
    private final int page;

    /**
     * The built inventory, assigned once populated.
     */
    private Inventory inventory;

    /**
     * Creates a holder for one rendered selection page.
     * @param passIds The full ordered snapshot of pass ids.
     * @param page The zero-based page index.
     */
    public PassSelectionHolder(List<String> passIds, int page) {
        this.passIds = passIds;
        this.page = page;
    }

    /**
     * Gets the full ordered snapshot of pass ids.
     * @return The pass ids.
     */
    public List<String> getPassIds() {
        return passIds;
    }

    /**
     * Gets the zero-based page index currently displayed.
     * @return The page index.
     */
    public int getPage() {
        return page;
    }

    /**
     * Assigns the built inventory.
     * @param inventory The inventory this holder owns.
     */
    void setInventory(Inventory inventory) {
        this.inventory = inventory;
    }

    /** {@inheritDoc} */
    @Override
    public Inventory getInventory() {
        return inventory;
    }
}
