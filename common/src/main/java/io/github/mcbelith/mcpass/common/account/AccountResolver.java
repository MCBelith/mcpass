package io.github.mcbelith.mcpass.common.account;

import io.github.mcbelith.mcpass.api.model.Account;
import io.github.mcbelith.mcpass.api.model.AccountTypes;

import java.util.UUID;

/**
 * Decides which account owns a player's passes.
 *
 * <p>Every player owns their passes through the {@code player} account, keyed by
 * the player UUID. MCIdentity gives each player one character that wears one
 * profession at a time, so the profession worn never changes the owner.</p>
 */
public interface AccountResolver {

    /**
     * Turns a player into their pass account.
     * @param playerUuid The player's UUID.
     * @return The account, or why there is none.
     */
    AccountLookup lookup(UUID playerUuid);

    /**
     * Gets the account type this binding hands out.
     * @return The account type, {@code player} for {@link #players()}.
     */
    String type();

    /**
     * Binds every player to their own player account.
     * @return The resolver.
     */
    static AccountResolver players() {
        return new AccountResolver() {
            @Override
            public AccountLookup lookup(UUID playerUuid) {
                return AccountLookup.found(Account.player(playerUuid));
            }

            @Override
            public String type() {
                return AccountTypes.PLAYER;
            }
        };
    }
}
