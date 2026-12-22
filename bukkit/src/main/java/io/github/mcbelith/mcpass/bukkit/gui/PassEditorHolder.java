package io.github.mcbelith.mcpass.bukkit.gui;

/**
 * One page of a pass's item editor. The items are the inventory itself.
 */
public final class PassEditorHolder extends MenuHolder {

    final String passId;
    /** The one-based page. */
    final int page;
    /** Whether the Next arrow is shown. */
    final boolean hasNext;

    PassEditorHolder(String passId, int page, boolean hasNext) {
        this.passId = passId;
        this.page = page;
        this.hasNext = hasNext;
    }
}
