package io.github.mcbelith.mcpass.common;

import io.github.mcbelith.mcpass.api.PassProvider;
import io.github.mcbelith.mcpass.api.db.IMCPassDB;
import io.github.mcbelith.mcpass.api.model.MCPass;

import java.time.Instant;
import java.util.Collection;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/**
 * Global provider for the MCPass API.
 *
 * <p>Acts as the central hub for every pass database operation, exposed as a
 * public static singleton and initialized by MCPass when its database comes up.
 * Consumers key everything by the owning identity UUID (resolved through
 * MCIdentity), never the player's base UUID.</p>
 */
public class MCPassProvider implements PassProvider {

    /**
     * The singleton instance of the pass provider.
     */
    public static MCPassProvider instance;

    /**
     * The instance of the pass database.
     */
    private final IMCPassDB database;

    /**
     * Initializes the pass provider with a database.
     * @param db The database implementation to use.
     */
    public MCPassProvider(IMCPassDB db) {
        this.database = Objects.requireNonNull(db, "Database cannot be null");
        instance = this;
    }

    /**
     * Gets whether the pass database has been initialized.
     * @return True if initialized.
     */
    public static boolean hasDatabase() {
        return instance != null && instance.database != null;
    }

    /** {@inheritDoc} */
    @Override
    public CompletableFuture<Void> createPass(UUID identityUuid, String mcpassId) {
        return database.createPass(identityUuid, lower(mcpassId));
    }

    /** {@inheritDoc} */
    @Override
    public CompletableFuture<Optional<MCPass>> getPass(UUID identityUuid, String mcpassId) {
        return database.getPass(identityUuid, lower(mcpassId));
    }

    /** {@inheritDoc} */
    @Override
    public CompletableFuture<Collection<MCPass>> getPasses(UUID identityUuid) {
        return database.getPasses(identityUuid);
    }

    /** {@inheritDoc} */
    @Override
    public CompletableFuture<Optional<MCPass>> getActivePass(UUID identityUuid) {
        return database.getActivePass(identityUuid);
    }

    /** {@inheritDoc} */
    @Override
    public CompletableFuture<Boolean> hasPass(UUID identityUuid, String mcpassId) {
        return database.hasPass(identityUuid, lower(mcpassId));
    }

    /**
     * Makes one pass the identity's active pass. The pass is created if the
     * identity does not own it yet (ownership is idempotent), every other pass
     * the identity owns is deactivated, and the RAM active-pass cache is
     * refreshed so hot-path lookups stay in sync.
     * @param identityUuid The owning identity UUID.
     * @param mcpassId The pass definition code to activate.
     * @return A CompletableFuture that completes when the switch is applied.
     */
    @Override
    public CompletableFuture<Void> setActivePass(UUID identityUuid, String mcpassId) {
        String code = lower(mcpassId);
        return database.createPass(identityUuid, code)
            .thenCompose(v -> database.setActivePass(identityUuid, code))
            .thenRun(() -> MCPassManager.cacheActivePass(identityUuid, code));
    }

    /** {@inheritDoc} */
    @Override
    public CompletableFuture<Void> clearActivePass(UUID identityUuid) {
        return database.clearActivePass(identityUuid)
            .thenRun(() -> MCPassManager.cacheActivePass(identityUuid, null));
    }

    /** {@inheritDoc} */
    @Override
    public CompletableFuture<Void> addPoints(UUID identityUuid, String mcpassId, int amount) {
        return database.addPoints(identityUuid, lower(mcpassId), amount);
    }

    /** {@inheritDoc} */
    @Override
    public CompletableFuture<Void> setPoints(UUID identityUuid, String mcpassId, int points) {
        return database.setPoints(identityUuid, lower(mcpassId), points);
    }

    /** {@inheritDoc} */
    @Override
    public CompletableFuture<Void> setTimeEnd(UUID identityUuid, String mcpassId, Instant timeEnd) {
        return database.setTimeEnd(identityUuid, lower(mcpassId), timeEnd);
    }

    /**
     * Reads the RAM-cached active pass code for an identity, if one is loaded.
     * Synchronous and RAM-only, so it is safe to call on hot paths.
     * @param identityUuid The owning identity UUID.
     * @return The cached active pass code, or empty when none is cached.
     */
    public Optional<String> getCachedActivePass(UUID identityUuid) {
        return MCPassManager.getCachedActivePass(identityUuid);
    }

    /**
     * Gracefully shuts down the pass provider and its database.
     */
    public void shutdown() {
        MCPassManager.clearCache();
        if (database != null) {
            database.shutdown();
        }
    }

    /**
     * Lower-cases a pass code, tolerating null values.
     * @param value The value to lower-case.
     * @return The lower-cased value, or null if the input was null.
     */
    private static String lower(String value) {
        return value != null ? value.toLowerCase() : null;
    }
}
