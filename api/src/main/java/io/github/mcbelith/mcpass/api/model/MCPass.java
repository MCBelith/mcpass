package io.github.mcbelith.mcpass.api.model;

import io.github.mcengine.mclibs.api.account.Account;

import java.time.Instant;

/**
 * Represents a single pass owned by an account.
 *
 * <p>A pass is bound to an {@link Account}: for a player, the {@code player}
 * account keyed by the player UUID. An account may
 * own many passes at once, but only one of them is {@link #isActive() active}
 * at any time.</p>
 */
public interface MCPass {

    /**
     * Gets the database row id of this pass.
     * @return The auto-incremented primary key, or {@code -1} when the pass has
     *         not been persisted yet.
     */
    long getId();

    /**
     * Gets the account that owns this pass.
     * @return The owning account.
     */
    Account getAccount();

    /**
     * Gets the pass definition code this row represents (for example the season
     * or tier code). Bound to the owning account by {@link #getAccount()}.
     * @return The pass identifier.
     */
    String getMcpassId();

    /**
     * Gets whether this is the account's single active pass.
     * @return true when this pass is the active one.
     */
    boolean isActive();

    /**
     * Gets the accumulated progress points for this pass.
     * @return The current point total.
     */
    int getPoints();

    /**
     * Gets the moment this pass expires.
     * @return The expiry instant, or {@code null} when the pass never expires.
     */
    Instant getTimeEnd();

    /**
     * Asks whether the end of this pass has passed.
     * @return True once it has; an ended pass is not activated and sells no levels.
     */
    default boolean hasEnded() {
        return getTimeEnd() != null && !getTimeEnd().isAfter(Instant.now());
    }

    /**
     * Gets the level this pass has reached; levels are bought with the pass's
     * currency (see {@link MCPassDefinition#getCurrency()}).
     * @return The level, {@code 0} until the first level is bought.
     */
    default int getLevel() {
        return 0;
    }
}
