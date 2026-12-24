package io.github.mcbelith.mcpass.common;

import io.github.mcbelith.mcpass.api.db.IMCPassDB;
import io.github.mcengine.mclibs.api.account.Account;

import java.util.concurrent.CompletableFuture;

/**
 * Activates a pass, granting it first when the account does not own it.
 */
final class PassActivation {

    private PassActivation() {
    }

    static CompletableFuture<Void> activate(IMCPassDB database, Account account, String code) {
        return database.createPass(account, code)
            .thenCompose(v -> database.setActivePass(account, code));
    }
}
