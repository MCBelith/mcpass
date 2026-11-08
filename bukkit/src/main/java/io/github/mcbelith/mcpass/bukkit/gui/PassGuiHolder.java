package io.github.mcbelith.mcpass.bukkit.gui;

import io.github.mcbelith.mcpass.api.model.Account;
import io.github.mcbelith.mcpass.api.model.MCPass;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;

import java.util.List;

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
     * The account whose passes are shown.
     */
    private final Account account;

    /**
     * The full, ordered snapshot of passes for this menu.
     */
    private final List<MCPass> passes;

    /**
     * The account's active pass, shown in the control row of the Available
     * menu; null when there is no active pass or on the Unavailable menu.
     */
    private final MCPass activePass;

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
     * @param type The menu.
     * @param account The owning account.
     * @param passes The full snapshot of passes for the menu.
     * @param activePass The active pass shown in the control row, or null.
     * @param page The zero-based page index.
     */
    public PassGuiHolder(PassGuiType type, Account account, List<MCPass> passes, MCPass activePass, int page) {
        this.type = type;
        this.account = account;
        this.passes = passes;
        this.activePass = activePass;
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
     * Gets the account whose passes are shown.
     * @return The owning account.
     */
    public Account getAccount() {
        return account;
    }

    /**
     * Gets the full snapshot of passes for this menu.
     * @return The passes.
     */
    public List<MCPass> getPasses() {
        return passes;
    }

    /**
     * Gets the active pass shown in the control row, if any.
     * @return The active pass, or null.
     */
    public MCPass getActivePass() {
        return activePass;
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
