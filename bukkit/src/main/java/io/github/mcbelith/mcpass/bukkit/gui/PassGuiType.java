package io.github.mcbelith.mcpass.bukkit.gui;

/**
 * The three tiers of the pass menu system.
 */
public enum PassGuiType {

    /**
     * The single active pass, with its points, progress, and remaining time.
     */
    ACTIVE("Active Pass"),

    /**
     * Owned passes that are not active and have not ended.
     */
    AVAILABLE("Available Passes"),

    /**
     * Passes that have ended, labelled Succeeded or Expired.
     */
    ENDED("Ended Passes");

    /**
     * The human-readable inventory title for this tier.
     */
    private final String title;

    /**
     * @param title The inventory title.
     */
    PassGuiType(String title) {
        this.title = title;
    }

    /**
     * Gets the inventory title for this tier.
     * @return The title.
     */
    public String getTitle() {
        return title;
    }
}
