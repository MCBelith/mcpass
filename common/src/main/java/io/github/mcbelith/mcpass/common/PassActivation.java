package io.github.mcbelith.mcpass.common;

import io.github.mcbelith.mcpass.api.db.IMCPassDB;
import io.github.mcbelith.mcpass.api.model.MCPass;
import io.github.mcbelith.mcpass.common.reward.PassCatalog;
import io.github.mcbelith.mcpass.common.reward.PassTaskTracker;
import io.github.mcengine.mclibs.api.account.Account;

import java.util.concurrent.CompletableFuture;

/**
 * Switches the active pass of an account, and with it the pass its actions count for.
 */
public final class PassActivation {

    private final IMCPassDB database;
    private final PassCatalog catalog;
    private final PassTaskTracker tracker;

    /**
     * Creates the switch.
     * @param database The pass storage.
     * @param catalog Tells whether a pass is over.
     * @param tracker Counts what the account does for its active pass.
     */
    public PassActivation(IMCPassDB database, PassCatalog catalog, PassTaskTracker tracker) {
        this.database = database;
        this.catalog = catalog;
        this.tracker = tracker;
    }

    /** Activates a pass, granting it first when the account does not own it. A pass that has ended stays as it is. */
    CompletableFuture<Void> activate(Account account, String code) {
        return catalog.season(code).thenCompose(season -> season.hasEnded()
                ? CompletableFuture.<Void>failedFuture(new PassEndedException(code)) : database.createPass(account, code))
            .thenCompose(v -> database.getPass(account, code))
            .thenCompose(pass -> pass.filter(MCPass::hasEnded).isPresent()
                ? CompletableFuture.<Void>failedFuture(new PassEndedException(code)) : database.setActivePass(account, code))
            .thenCompose(switched -> tracker.reload(account));
    }

    /** Deactivates every pass of an account. */
    CompletableFuture<Void> clear(Account account) {
        return database.clearActivePass(account).thenCompose(cleared -> tracker.reload(account));
    }
}
