package io.github.mcbelith.mcpass.bukkit.gui;

import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;

/**
 * {@link InventoryHolder} that marks an inventory as a pass item editor and
 * carries the pass id and page being edited.
 *
 * <p>The editor holds no item snapshot: the layout lives in the inventory itself
 * while it is open, and is persisted to (and re-read from) the database on save,
 * so the holder only needs to identify which pass and page the inventory
 * represents.</p>
 */
public class PassEditorHolder implements InventoryHolder {

    /**
     * The pass id being edited.
     */
    private final String passId;

    /**
     * The one-based page index being edited.
     */
    private final int page;

    /**
     * Whether a further page exists to navigate to, so the click handler only
     * turns to the next page when the Next button was actually shown.
     */
    private final boolean hasNext;

    /**
     * The built inventory, assigned once populated.
     */
    private Inventory inventory;

    /**
     * Creates a holder for one editor page.
     * @param passId The pass id being edited.
     * @param page The one-based page index.
     * @param hasNext Whether a further page is available from this one.
     */
    public PassEditorHolder(String passId, int page, boolean hasNext) {
        this.passId = passId;
        this.page = page;
        this.hasNext = hasNext;
    }

    /**
     * Gets the pass id being edited.
     * @return The pass id.
     */
    public String getPassId() {
        return passId;
    }

    /**
     * Gets the one-based page index being edited.
     * @return The page index.
     */
    public int getPage() {
        return page;
    }

    /**
     * Reports whether a further page is available from this one.
     * @return true when a Next button was shown for this page.
     */
    public boolean hasNext() {
        return hasNext;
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
