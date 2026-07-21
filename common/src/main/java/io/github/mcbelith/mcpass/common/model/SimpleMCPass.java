package io.github.mcbelith.mcpass.common.model;

import io.github.mcbelith.mcpass.api.model.MCPass;

import java.time.Instant;
import java.util.UUID;

/**
 * Immutable {@link MCPass} value returned by every storage backend.
 *
 * <p>Backends read a row (or document, or JSON object) and hand back one of
 * these, so the mapping from storage to the API model lives in one place instead
 * of being repeated as an anonymous class in each backend.</p>
 */
public final class SimpleMCPass implements MCPass {

    /**
     * The database row id, or {@code -1} when not persisted.
     */
    private final long id;

    /**
     * The owning identity UUID.
     */
    private final UUID identityUuid;

    /**
     * The pass definition code.
     */
    private final String mcpassId;

    /**
     * Whether this is the identity's active pass.
     */
    private final boolean active;

    /**
     * The accumulated progress points.
     */
    private final int points;

    /**
     * The expiry instant, or {@code null} when the pass never expires.
     */
    private final Instant timeEnd;

    /**
     * Creates a pass value.
     * @param id The database row id, or {@code -1} when not persisted.
     * @param identityUuid The owning identity UUID.
     * @param mcpassId The pass definition code.
     * @param active Whether this is the identity's active pass.
     * @param points The accumulated progress points.
     * @param timeEnd The expiry instant, or {@code null} for no expiry.
     */
    public SimpleMCPass(long id, UUID identityUuid, String mcpassId, boolean active, int points, Instant timeEnd) {
        this.id = id;
        this.identityUuid = identityUuid;
        this.mcpassId = mcpassId;
        this.active = active;
        this.points = points;
        this.timeEnd = timeEnd;
    }

    /** {@inheritDoc} */
    @Override
    public long getId() {
        return id;
    }

    /** {@inheritDoc} */
    @Override
    public UUID getIdentityUuid() {
        return identityUuid;
    }

    /** {@inheritDoc} */
    @Override
    public String getMcpassId() {
        return mcpassId;
    }

    /** {@inheritDoc} */
    @Override
    public boolean isActive() {
        return active;
    }

    /** {@inheritDoc} */
    @Override
    public int getPoints() {
        return points;
    }

    /** {@inheritDoc} */
    @Override
    public Instant getTimeEnd() {
        return timeEnd;
    }
}
