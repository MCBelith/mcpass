package io.github.mcbelith.mcpass.common.account;

import io.github.mcbelith.mcpass.api.model.Account;

import java.util.Objects;
import java.util.Optional;

/**
 * The outcome of turning a player into their pass account: the account, or the
 * reason there is none, written for the player.
 *
 * @param account The account, or null when there is none.
 * @param problem Why there is no account, or null when there is one.
 */
public record AccountLookup(Account account, String problem) {

    /**
     * Requires exactly one of the two fields.
     */
    public AccountLookup {
        if ((account == null) == (problem == null)) {
            throw new IllegalArgumentException("exactly one of account and problem must be set");
        }
    }

    /**
     * A lookup that found the account.
     * @param account The account.
     * @return The lookup.
     */
    public static AccountLookup found(Account account) {
        return new AccountLookup(Objects.requireNonNull(account, "account"), null);
    }

    /**
     * A lookup that found no account.
     * @param problem Why, written for the player.
     * @return The lookup.
     */
    public static AccountLookup missing(String problem) {
        return new AccountLookup(null, Objects.requireNonNull(problem, "problem"));
    }

    /**
     * Gets the account.
     * @return The account, or empty when the lookup found none.
     */
    public Optional<Account> asOptional() {
        return Optional.ofNullable(account);
    }
}
