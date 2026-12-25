package io.github.mcbelith.mcpass.common;

import io.github.mcbelith.mcpass.api.db.IMCPassDB;
import io.github.mcbelith.mcpass.api.model.MCPass;
import io.github.mcengine.mclibs.api.account.Account;

import java.util.concurrent.CompletableFuture;

/**
 * Activates a pass, granting it first when the account does not own it.
 * A pass that has ended stays as it is.
 */
final class PassActivation {

    private PassActivation() {
    }

    static CompletableFuture<Void> activate(IMCPassDB database, Account account, String code) {
        return database.createPass(account, code)
            .thenCompose(v -> database.getPass(account, code))
            .thenCompose(pass -> pass.filter(MCPass::hasEnded).isPresent()
                ? CompletableFuture.failedFuture(new PassEndedException(code))
                : database.setActivePass(account, code));
    }
}
