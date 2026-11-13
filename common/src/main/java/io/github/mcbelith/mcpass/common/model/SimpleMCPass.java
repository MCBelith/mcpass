package io.github.mcbelith.mcpass.common.model;

import io.github.mcbelith.mcpass.api.model.Account;
import io.github.mcbelith.mcpass.api.model.MCPass;

import java.time.Instant;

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
     * The owning account.
     */
    private final Account account;

    /**
     * The pass definition code.
     */
    private final String mcpassId;

    /**
     * Whether this is the account's active pass.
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
     * The level reached; 0 until the first level is bought.
     */
    private final int level;

    /**
     * Creates a pass value.
     * @param id The database row id, or {@code -1} when not persisted.
     * @param account The owning account.
     * @param mcpassId The pass definition code.
     * @param active Whether this is the account's active pass.
     * @param points The accumulated progress points.
     * @param timeEnd The expiry instant, or {@code null} for no expiry.
     */
    public SimpleMCPass(long id, Account account, String mcpassId, boolean active, int points, Instant timeEnd) {
        this(id, account, mcpassId, active, points, timeEnd, 0);
    }

    /**
     * Creates a pass value with a level.
     * @param id The row id, or -1 when not persisted.
     * @param account The owning account.
     * @param mcpassId The pass definition code.
     * @param active Whether this is the active pass.
     * @param points The progress points.
     * @param timeEnd The expiry, or null for none.
     * @param level The level reached, never below zero.
     */
    public SimpleMCPass(long id, Account account, String mcpassId, boolean active, int points, Instant timeEnd,
                        int level) {
        this.level = Math.max(0, level);
        this.id = id;
        this.account = account;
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
    public Account getAccount() {
        return account;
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

    /** {@inheritDoc} */
    @Override
    public int getLevel() {
        return level;
    }
}
