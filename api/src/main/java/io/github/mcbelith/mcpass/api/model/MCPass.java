package io.github.mcbelith.mcpass.api.model;

import java.time.Instant;
import java.util.UUID;

/**
 * Represents a single pass owned by an identity.
 *
 * <p>A pass is always bound to an <strong>identity UUID</strong> (the active
 * identity resolved through MCIdentity), never to a player's base UUID. An
 * identity may own many passes at once, but only one of them is
 * {@link #isActive() active} at any time.</p>
 */
public interface MCPass {

    /**
     * Gets the database row id of this pass.
     * @return The auto-incremented primary key, or {@code -1} when the pass has
     *         not been persisted yet.
     */
    long getId();

    /**
     * Gets the identity UUID that owns this pass.
     * @return The owning identity UUID.
     */
    UUID getIdentityUuid();

    /**
     * Gets the pass definition code this row represents (for example the season
     * or tier code). Bound to the owning identity by {@link #getIdentityUuid()}.
     * @return The pass identifier.
     */
    String getMcpassId();

    /**
     * Gets whether this is the identity's single active pass.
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
}
