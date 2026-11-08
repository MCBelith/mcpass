package io.github.mcbelith.mcpass.api.model;

import java.util.regex.Pattern;

/**
 * The account types MCPass knows by name, and the rule every account type follows.
 *
 * <p>An account type is a lower-case snake_case word starting with a letter, at most
 * {@value #MAX_LENGTH} characters, so the {@code account_type} column of any backend
 * can hold it. {@link #PLAYER} and {@link #IDENTITY} are the two MCPass binds a player
 * to; any other valid type (a clan, a guild, a world) may own passes through the API.</p>
 */
public final class AccountTypes {

    /**
     * A player's own account, keyed by the player UUID. Used when MCIdentity is not installed.
     */
    public static final String PLAYER = "player";

    /**
     * An MCIdentity identity, keyed by the identity UUID. Used when MCIdentity is bound.
     */
    public static final String IDENTITY = "identity";

    /**
     * The longest account type every backend stores.
     */
    public static final int MAX_LENGTH = 50;

    /**
     * The shape of a valid account type.
     */
    private static final Pattern TYPE = Pattern.compile("[a-z][a-z0-9_]{0," + (MAX_LENGTH - 1) + "}");

    /**
     * Prevents instantiation: this class holds constants and a validator only.
     */
    private AccountTypes() {
    }

    /**
     * Reports whether a text is a valid account type.
     * @param type The candidate type; may be null.
     * @return True when it is lower-case snake_case, starts with a letter, and fits {@value #MAX_LENGTH} characters.
     */
    public static boolean isValid(String type) {
        return type != null && TYPE.matcher(type).matches();
    }
}
