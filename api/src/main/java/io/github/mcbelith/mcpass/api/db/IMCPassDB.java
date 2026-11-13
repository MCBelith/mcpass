package io.github.mcbelith.mcpass.api.db;

import io.github.mcbelith.mcpass.api.model.Account;
import io.github.mcbelith.mcpass.api.model.MCPass;
import io.github.mcbelith.mcpass.api.model.MCPassDefinition;

import java.time.Instant;
import java.util.Collection;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/**
 * Interface for MCPass database operations.
 *
 * <p>The contract mirrors the {@code IMCIdentityDB} storage abstraction used by
 * MCIdentity: every operation is asynchronous and every backend (SQLite, MySQL,
 * PostgreSQL, MongoDB, and the central REST server) implements this same
 * interface, so gameplay code never knows which storage is active.</p>
 *
 * <p><strong>Account binding.</strong> Every pass is keyed by its owning
 * {@link Account} — an {@code account_type} plus an {@code account_uuid}. MCPass
 * binds a player to their active MCIdentity identity when MCIdentity is installed
 * and to the player account otherwise. An account may own several passes at once,
 * but implementations must guarantee at most one is {@code is_active} at a time:
 * see {@link #setActivePass(Account, String)}.</p>
 *
 * <p><strong>Failure semantics.</strong> Reads resolve to their neutral
 * fallback (empty optional, empty collection, {@code false}) and writes complete
 * normally after logging, while {@link #createPass(UUID, String)},
 * {@link #setActivePass(UUID, String)}, and {@link #initializeSchema()} complete
 * exceptionally so callers can react.</p>
 */
public interface IMCPassDB {

    /**
     * Initializes the database schema, creating the {@code mcpass_accounts}
     * ownership table and the {@code mcpass_id} / {@code mcpass_items} pass
     * definition tables if they do not exist.
     * @return A CompletableFuture that completes when initialization is finished.
     */
    CompletableFuture<Void> initializeSchema();

    /**
     * Creates a new owned pass for an account. The pass starts inactive with
     * zero points and no expiry; ownership is idempotent, so creating a pass an
     * account already owns is a no-op.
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
     * pass the account owns in the same operation so at most one is ever
     * active. Implementations must apply this atomically.
     * @param account The owning account.
     * @param mcpassId The pass definition code to activate.
     * @return A CompletableFuture that completes when the switch is applied.
     */
    CompletableFuture<Void> setActivePass(Account account, String mcpassId);

    /**
     * Deactivates every pass owned by an account, leaving it with no active
     * pass.
     * @param account The owning account.
     * @return A CompletableFuture that completes when cleared.
     */
    CompletableFuture<Void> clearActivePass(Account account);

    /**
     * Atomically adds points to a pass's progress. Negative amounts subtract;
     * the stored value never drops below zero.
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

    // --- Pass definitions and editor item pages ---

    /**
     * Creates or updates a pass definition, setting its head texture. Definitions
     * are keyed by pass id in the {@code mcpass_id} table and are global, not
     * bound to any account.
     * @param passId The pass id (its name/code).
     * @param headTexture The Base64 head texture value; blank for a plain head.
     * @return A CompletableFuture that completes when the definition is saved.
     */
    CompletableFuture<Void> savePassDefinition(String passId, String headTexture);

    /**
     * Retrieves a single pass definition by id.
     * @param passId The pass id.
     * @return A CompletableFuture containing the definition if it exists.
     */
    CompletableFuture<Optional<MCPassDefinition>> getPassDefinition(String passId);

    /**
     * Retrieves every pass definition, used to populate the editor selection
     * menu.
     * @return A CompletableFuture containing all definitions.
     */
    CompletableFuture<Collection<MCPassDefinition>> getPassDefinitions();

    /**
     * Saves one page of editor item contents for a pass, replacing any existing
     * page with the same index. Contents are the Base64 serialization of the
     * page's item layout, preserving each item's slot.
     * @param passId The pass id the page belongs to.
     * @param page The one-based page index.
     * @param contentsBase64 The Base64-encoded item layout for the page.
     * @return A CompletableFuture that completes when the page is saved.
     */
    CompletableFuture<Void> savePassItems(String passId, int page, String contentsBase64);

    /**
     * Retrieves one page of a pass's editor item contents.
     * @param passId The pass id.
     * @param page The one-based page index.
     * @return A CompletableFuture containing the Base64 contents if the page
     *         exists.
     */
    CompletableFuture<Optional<String>> getPassItems(String passId, int page);

    /**
     * Reports the highest saved page index for a pass, used to bound editor
     * navigation. Resolves to {@code 0} when the pass has no saved pages.
     * @param passId The pass id.
     * @return A CompletableFuture with the highest page index, or {@code 0}.
     */
    CompletableFuture<Integer> getPassItemPageCount(String passId);

    // --- Levels ---

    /**
     * Sets the currency, price per level, and level cap a pass sells levels for,
     * leaving its head texture and items untouched. Does nothing when the pass
     * is not defined.
     * @param passId The pass id.
     * @param currency The MCEconomy currency code, or blank to stop selling levels.
     * @param levelCost The price of one level.
     * @param maxLevel The level cap.
     * @return A CompletableFuture that completes when saved; a backend that
     *         predates levels completes it exceptionally.
     */
    default CompletableFuture<Void> savePassCurrency(String passId, String currency, long levelCost, int maxLevel) {
        return CompletableFuture.failedFuture(new UnsupportedOperationException("This backend does not store pass levels"));
    }

    /**
     * Moves a pass from one level to another only when it is still at the
     * expected level, so two concurrent purchases cannot both succeed.
     * @param account The owning account.
     * @param mcpassId The pass definition code.
     * @param expected The level the pass must be at.
     * @param next The level to set.
     * @return A CompletableFuture resolving to true when the level changed; a
     *         backend that predates levels completes it exceptionally.
     */
    default CompletableFuture<Boolean> compareAndSetLevel(Account account, String mcpassId, int expected, int next) {
        return CompletableFuture.failedFuture(new UnsupportedOperationException("This backend does not store pass levels"));
    }

    /**
     * Gracefully shuts down the database connection pool or client.
     */
    void shutdown();
}
