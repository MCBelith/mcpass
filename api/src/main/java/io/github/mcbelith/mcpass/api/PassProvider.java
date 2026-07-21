package io.github.mcbelith.mcpass.api;

import io.github.mcbelith.mcpass.api.model.MCPass;

import java.time.Instant;
import java.util.Collection;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/**
 * Main API service for managing passes.
 *
 * <p>All operations are keyed by the owning <strong>identity UUID</strong>. A
 * consumer resolves that UUID through MCIdentity
 * ({@code MCIdentityProvider.instance.getActiveIdentity(playerUuid)}) and passes
 * it here, so pass progress follows the active identity rather than the human
 * behind it.</p>
 */
public interface PassProvider {

    /**
     * Grants an identity ownership of a pass.
     * @param identityUuid The owning identity UUID.
     * @param mcpassId The pass definition code.
     * @return A CompletableFuture that completes when created.
     */
    CompletableFuture<Void> createPass(UUID identityUuid, String mcpassId);

    /**
     * Retrieves a specific pass owned by an identity.
     * @param identityUuid The owning identity UUID.
     * @param mcpassId The pass definition code.
     * @return A CompletableFuture containing the pass if owned.
     */
    CompletableFuture<Optional<MCPass>> getPass(UUID identityUuid, String mcpassId);

    /**
     * Retrieves every pass owned by an identity.
     * @param identityUuid The owning identity UUID.
     * @return A CompletableFuture containing the identity's passes.
     */
    CompletableFuture<Collection<MCPass>> getPasses(UUID identityUuid);

    /**
     * Retrieves the identity's single active pass, if any.
     * @param identityUuid The owning identity UUID.
     * @return A CompletableFuture containing the active pass, or empty.
     */
    CompletableFuture<Optional<MCPass>> getActivePass(UUID identityUuid);

    /**
     * Reports whether an identity owns the given pass.
     * @param identityUuid The owning identity UUID.
     * @param mcpassId The pass definition code.
     * @return A CompletableFuture resolving to true when the pass is owned.
     */
    CompletableFuture<Boolean> hasPass(UUID identityUuid, String mcpassId);

    /**
     * Makes one owned pass the identity's active pass, deactivating every other
     * pass the identity owns so at most one is ever active.
     * @param identityUuid The owning identity UUID.
     * @param mcpassId The pass definition code to activate.
     * @return A CompletableFuture that completes when the switch is applied.
     */
    CompletableFuture<Void> setActivePass(UUID identityUuid, String mcpassId);

    /**
     * Deactivates every pass owned by an identity.
     * @param identityUuid The owning identity UUID.
     * @return A CompletableFuture that completes when cleared.
     */
    CompletableFuture<Void> clearActivePass(UUID identityUuid);

    /**
     * Atomically adds points to a pass's progress (negative to subtract).
     * @param identityUuid The owning identity UUID.
     * @param mcpassId The pass definition code.
     * @param amount The signed amount of points to add.
     * @return A CompletableFuture that completes when updated.
     */
    CompletableFuture<Void> addPoints(UUID identityUuid, String mcpassId, int amount);

    /**
     * Sets a pass's progress points to an exact value.
     * @param identityUuid The owning identity UUID.
     * @param mcpassId The pass definition code.
     * @param points The new point total.
     * @return A CompletableFuture that completes when updated.
     */
    CompletableFuture<Void> setPoints(UUID identityUuid, String mcpassId, int points);

    /**
     * Sets the expiry of a pass.
     * @param identityUuid The owning identity UUID.
     * @param mcpassId The pass definition code.
     * @param timeEnd The expiry instant, or {@code null} to clear it.
     * @return A CompletableFuture that completes when updated.
     */
    CompletableFuture<Void> setTimeEnd(UUID identityUuid, String mcpassId, Instant timeEnd);
}
