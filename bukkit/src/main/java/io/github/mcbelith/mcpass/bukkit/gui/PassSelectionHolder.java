package io.github.mcbelith.mcpass.bukkit.gui;

import java.util.List;

/**
 * One page of the editor's pass selection, with every pass id in order.
 */
public final class PassSelectionHolder extends MenuHolder {

    final List<String> passIds;
    /** The zero-based page. */
    final int page;

    PassSelectionHolder(List<String> passIds, int page) {
        this.passIds = passIds;
        this.page = page;
    }
}
