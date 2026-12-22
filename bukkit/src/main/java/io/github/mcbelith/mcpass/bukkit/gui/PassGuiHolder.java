package io.github.mcbelith.mcpass.bukkit.gui;

import io.github.mcbelith.mcpass.api.model.MCPass;
import io.github.mcengine.mclibs.api.account.Account;

import java.util.List;

/**
 * One page of a pass menu, with every pass of the menu, so that turning a page
 * reads nothing from storage.
 */
public final class PassGuiHolder extends MenuHolder {

    final PassGuiType type;
    final Account account;
    final List<MCPass> passes;
    /** The active pass in the control bar; null when there is none. */
    final MCPass activePass;
    /** The zero-based page. */
    final int page;

    PassGuiHolder(PassGuiType type, Account account, List<MCPass> passes, MCPass activePass, int page) {
        this.type = type;
        this.account = account;
        this.passes = passes;
        this.activePass = activePass;
        this.page = page;
    }
}
