package io.github.mcbelith.mcpass.api.model;

import java.util.Objects;
import java.util.UUID;

/**
 * The owner of a pass: an {@code account_type} plus an {@code account_uuid}, the
 * same generic account key MCEconomy uses.
 *
 * <p>With MCIdentity bound, a player's passes belong to their active identity
 * ({@code identity}, identity UUID); without it, to the player
 * ({@code player}, player UUID).</p>
 *
 * @param type The account type, see {@link AccountTypes}.
 * @param uuid The account's identifier within that type.
 */
public record Account(String type, UUID uuid) {

    /**
     * Validates the account.
     * @throws NullPointerException When {@code uuid} is null.
     * @throws IllegalArgumentException When {@code type} is not a valid account type.
     */
    public Account {
        Objects.requireNonNull(uuid, "uuid");
        if (!AccountTypes.isValid(type)) {
            throw new IllegalArgumentException("account type must be lower-case snake_case starting with a letter, "
                + "at most " + AccountTypes.MAX_LENGTH + " characters");
        }
    }

    /**
     * Creates a player account.
     * @param playerUuid The player UUID.
     * @return The {@code player} account.
     */
    public static Account player(UUID playerUuid) {
        return new Account(AccountTypes.PLAYER, playerUuid);
    }

    /**
     * Creates an MCIdentity identity account.
     * @param identityUuid The identity UUID.
     * @return The {@code identity} account.
     */
    public static Account identity(UUID identityUuid) {
        return new Account(AccountTypes.IDENTITY, identityUuid);
    }

    /**
     * Formats the account as {@code type:uuid}.
     * @return The account key.
     */
    @Override
    public String toString() {
        return type + ":" + uuid;
    }
}
