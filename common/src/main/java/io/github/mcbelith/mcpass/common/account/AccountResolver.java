package io.github.mcbelith.mcpass.common.account;

import io.github.mcbelith.mcpass.api.model.Account;
import io.github.mcbelith.mcpass.api.model.AccountTypes;

import java.util.Objects;
import java.util.UUID;

/**
 * Decides which account owns a player's passes.
 *
 * <p>Three bindings exist, chosen once at enable time:</p>
 * <ul>
 *   <li>{@link #players()} — MCIdentity is not installed: the {@code player}
 *       account, keyed by the player UUID.</li>
 *   <li>{@link #identities(IdentitySource)} — MCIdentity is bound: the
 *       {@code identity} account of the identity the player has equipped; a
 *       player with none equipped has no pass account until they equip one.</li>
 *   <li>{@link #unavailable(String)} — MCIdentity is installed but could not be
 *       read: nobody has a pass account, so existing identity passes are never
 *       shadowed by new player passes.</li>
 * </ul>
 */
public interface AccountResolver {

    /**
     * The problem reported while MCIdentity is still starting.
     */
    String IDENTITY_NOT_READY = "MCIdentity is not ready yet. Try again shortly.";

    /**
     * The problem reported to a player with no identity equipped.
     */
    String NO_ACTIVE_IDENTITY = "You need an active identity first.";

    /**
     * Turns a player into their pass account.
     * @param playerUuid The player's UUID.
     * @return The account, or why there is none.
     */
    AccountLookup lookup(UUID playerUuid);

    /**
     * Gets the account type this binding hands out.
     * @return {@code player}, {@code identity}, or {@code none} when unavailable.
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

    /**
     * Binds every player to their active MCIdentity identity.
     * @param identities The MCIdentity reader.
     * @return The resolver.
     */
    static AccountResolver identities(IdentitySource identities) {
        Objects.requireNonNull(identities, "identities");
        return new AccountResolver() {
            @Override
            public AccountLookup lookup(UUID playerUuid) {
                if (!identities.isReady()) {
                    return AccountLookup.missing(IDENTITY_NOT_READY);
                }
                return identities.activeIdentityUuid(playerUuid)
                    .map(uuid -> AccountLookup.found(Account.identity(uuid)))
                    .orElseGet(() -> AccountLookup.missing(NO_ACTIVE_IDENTITY));
            }

            @Override
            public String type() {
                return AccountTypes.IDENTITY;
            }
        };
    }

    /**
     * Gives nobody a pass account.
     * @param problem Why, written for the player.
     * @return The resolver.
     */
    static AccountResolver unavailable(String problem) {
        AccountLookup missing = AccountLookup.missing(problem);
        return new AccountResolver() {
            @Override
            public AccountLookup lookup(UUID playerUuid) {
                return missing;
            }

            @Override
            public String type() {
                return "none";
            }
        };
    }
}
