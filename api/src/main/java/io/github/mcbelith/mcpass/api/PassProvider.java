package io.github.mcbelith.mcpass.api;

import io.github.mcengine.mclibs.api.account.Account;
import io.github.mcengine.mclibs.api.account.AccountTypes;
import io.github.mcbelith.mcpass.api.model.MCPass;

import java.time.Instant;
import java.util.Collection;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;

/**
 * Main API service for managing passes.
 *
 * <p>All operations are keyed by the owning {@link Account}. MCPass itself uses
 * {@code player} accounts, keyed by the player UUID; another plugin
 * may give passes to any account type {@link AccountTypes} accepts.</p>
 *
 * <p>An operation that did not work fails its future, so an empty answer always
 * means that there is nothing.</p>
 */
public interface PassProvider {

    /**
     * Grants an account ownership of a pass. The pass starts inactive with zero
     * points and no expiry; a pass the account already owns is left alone.
     * @param account The owning account.
     * @param mcpassId The pass definition code.
     * @return A CompletableFuture that completes when created.
     */
    CompletableFuture<Void> createPass(Account account, String mcpassId);

    /**
     * Retrieves a specific pass owned by an account.
     * @param account The owning account.
     * @param mcpassId The pass definition code.
     * @return A CompletableFuture containing the pass if owned.
     */
    CompletableFuture<Optional<MCPass>> getPass(Account account, String mcpassId);

    /**
     * Retrieves every pass owned by an account.
     * @param account The owning account.
     * @return A CompletableFuture containing the account's passes.
     */
    CompletableFuture<Collection<MCPass>> getPasses(Account account);

    /**
     * Retrieves the account's single active pass, if any.
     * @param account The owning account.
     * @return A CompletableFuture containing the active pass, or empty.
     */
    CompletableFuture<Optional<MCPass>> getActivePass(Account account);

    /**
     * Reports whether an account owns the given pass.
     * @param account The owning account.
     * @param mcpassId The pass definition code.
     * @return A CompletableFuture resolving to true when the pass is owned.
     */
    CompletableFuture<Boolean> hasPass(Account account, String mcpassId);

    /**
     * Makes one owned pass the account's active pass, deactivating every other
     * pass the account owns so at most one is ever active.
     * @param account The owning account.
     * @param mcpassId The pass definition code to activate.
     * @return A CompletableFuture that completes when the switch is applied.
     */
    CompletableFuture<Void> setActivePass(Account account, String mcpassId);

    /**
     * Deactivates every pass owned by an account.
     * @param account The owning account.
     * @return A CompletableFuture that completes when cleared.
     */
    CompletableFuture<Void> clearActivePass(Account account);

    /**
     * Atomically adds points to a pass's progress (negative to subtract).
     * The stored value never drops below zero.
     * @param account The owning account.
     * @param mcpassId The pass definition code.
     * @param amount The signed amount of points to add.
     * @return A CompletableFuture that completes when updated.
     */
    CompletableFuture<Void> addPoints(Account account, String mcpassId, int amount);

    /**
     * Sets a pass's progress points to an exact value.
     * @param account The owning account.
     * @param mcpassId The pass definition code.
     * @param points The new point total.
     * @return A CompletableFuture that completes when updated.
     */
    CompletableFuture<Void> setPoints(Account account, String mcpassId, int points);

    /**
     * Sets the expiry of a pass.
     * @param account The owning account.
     * @param mcpassId The pass definition code.
     * @param timeEnd The expiry instant, or {@code null} to clear it.
     * @return A CompletableFuture that completes when updated.
     */
    CompletableFuture<Void> setTimeEnd(Account account, String mcpassId, Instant timeEnd);

    /**
     * Moves a pass from one level to another only when it is still at the
     * expected level. Buying a level claims it this way before paying, so two
     * purchases racing each other can never both be charged.
     * @param account The owning account.
     * @param mcpassId The pass definition code.
     * @param expected The level the pass must be at.
     * @param next The level to set.
     * @return A CompletableFuture resolving to true when the level changed.
     */
    CompletableFuture<Boolean> compareAndSetLevel(Account account, String mcpassId, int expected, int next);
}
