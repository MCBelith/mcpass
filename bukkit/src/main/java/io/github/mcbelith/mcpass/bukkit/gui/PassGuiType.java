package io.github.mcbelith.mcpass.bukkit.gui;

/**
 * The two player-facing pass menus.
 */
public enum PassGuiType {

    /**
     * Owned passes that are not active and have not ended. The single active
     * pass is shown alongside them in the control row, never in the content
     * grid.
     */
    AVAILABLE("Available Passes"),

    /**
     * Passes that have ended, each labelled Succeeded or Expired in its lore.
     */
    UNAVAILABLE("Unavailable Passes");

    /**
     * The human-readable inventory title for this menu, before the page suffix.
     */
    private final String title;

    /**
     * @param title The inventory title.
     */
    PassGuiType(String title) {
        this.title = title;
    }

    /**
     * Gets the inventory title for this menu.
     * @return The title.
     */
    public String getTitle() {
        return title;
    }
}
