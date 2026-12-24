package io.github.mcbelith.mcpass.common;

import io.github.mcbelith.mcpass.api.db.IMCPassDB;
import io.github.mcbelith.mcpass.api.model.PassCurrencies;

import java.util.concurrent.CompletableFuture;

/**
 * Checks what a pass sells levels for before it is stored.
 */
final class PassCurrencySaver {

    private PassCurrencySaver() {
    }

    /** A blank currency stops the sale; refused values fail the future and store nothing. */
    static CompletableFuture<Void> save(IMCPassDB database, String passId, String currency,
                                        long levelCost, int maxLevel) {
        String code = PassCurrencies.normalize(currency);
        if (code.isEmpty()) {
            return database.savePassCurrency(passId, "", 0L, 0);
        }
        if (!PassCurrencies.isAllowed(code)) {
            return CompletableFuture.failedFuture(new IllegalArgumentException(PassCurrencies.isReserved(code)
                ? "The currency " + code + " is reserved for the server economy"
                : "A currency code is lower-case letters, digits, and underscores"));
        }
        if (levelCost < 1 || maxLevel < 1) {
            return CompletableFuture.failedFuture(
                new IllegalArgumentException("The level cost and the level cap must be at least 1"));
        }
        return database.savePassCurrency(passId, code, levelCost, maxLevel);
    }
}
