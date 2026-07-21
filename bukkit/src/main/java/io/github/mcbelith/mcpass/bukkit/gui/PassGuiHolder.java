package io.github.mcbelith.mcpass.bukkit.gui;

import io.github.mcbelith.mcpass.api.model.MCPass;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;

import java.util.List;
import java.util.UUID;

/**
 * {@link InventoryHolder} that marks an inventory as an MCPass menu and carries
 * the state needed to paginate it.
 *
 * <p>Because the holder keeps the full snapshot of passes for the tier, the
 * click listener can turn pages without touching the database again — it just
 * rebuilds the requested page from this snapshot.</p>
 */
public class PassGuiHolder implements InventoryHolder {

    /**
     * The tier this menu shows.
     */
    private final PassGuiType type;

    /**
     * The identity UUID whose passes are shown.
     */
    private final UUID identityUuid;

    /**
     * The full, ordered snapshot of passes for this tier.
     */
    private final List<MCPass> passes;

    /**
     * The zero-based page index currently displayed.
     */
    private final int page;

    /**
     * The built inventory, assigned once populated.
     */
    private Inventory inventory;

    /**
     * Creates a holder for one rendered page.
     * @param type The tier.
     * @param identityUuid The owning identity UUID.
     * @param passes The full snapshot of passes for the tier.
     * @param page The zero-based page index.
     */
    public PassGuiHolder(PassGuiType type, UUID identityUuid, List<MCPass> passes, int page) {
        this.type = type;
        this.identityUuid = identityUuid;
        this.passes = passes;
        this.page = page;
    }

    /**
     * Gets the tier this menu shows.
     * @return The tier.
     */
    public PassGuiType getType() {
        return type;
    }

    /**
     * Gets the owning identity UUID.
     * @return The identity UUID.
     */
    public UUID getIdentityUuid() {
        return identityUuid;
    }

    /**
     * Gets the full snapshot of passes for this tier.
     * @return The passes.
     */
    public List<MCPass> getPasses() {
        return passes;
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
