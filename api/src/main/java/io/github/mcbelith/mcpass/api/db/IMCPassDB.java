package io.github.mcbelith.mcpass.api.db;

import io.github.mcbelith.mcpass.api.model.MCPass;
import io.github.mcbelith.mcpass.api.model.MCPassDefinition;
import io.github.mcengine.mclibs.api.account.Account;

import java.time.Instant;
import java.util.Collection;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;

/**
 * The storage contract every MCPass backend implements: SQLite, MySQL,
 * PostgreSQL, MongoDB and the central REST server.
 *
 * <p>It holds the passes of accounts, keyed by the owning {@link Account}, and
 * the pass definitions and editor item pages, which belong to no account. Every
 * operation is asynchronous, and one that did not work fails its future.</p>
 */
public interface IMCPassDB {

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


    /**
     * Initializes the database schema, creating the {@code mcpass_accounts}
     * ownership table and the {@code mcpass_id} / {@code mcpass_items} pass
     * definition tables if they do not exist.
     * @return A CompletableFuture that completes when initialization is finished.
     */
    CompletableFuture<Void> initializeSchema();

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
     * Changes the display name of a pass definition. The id, and so every row that
     * refers to the pass, stays as it is. An unknown id changes nothing.
     * @param passId The pass id.
     * @param name The new display name.
     * @return Completes when stored.
     */
    CompletableFuture<Void> renamePass(String passId, String name);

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

    /**
     * Sets the currency, price per level, and level cap a pass sells levels for,
     * leaving its head texture and items untouched. Does nothing when the pass
     * is not defined.
     * @param passId The pass id.
     * @param currency The MCEconomy currency code, or blank to stop selling levels.
     * @param levelCost The price of one level.
     * @param maxLevel The level cap.
     * @return A CompletableFuture that completes when saved.
     */
    CompletableFuture<Void> savePassCurrency(String passId, String currency, long levelCost, int maxLevel);

    /**
     * Gets what this backend keeps about the rewards of passes.
     * @return The reward storage, which closes with this backend.
     */
    PassRewardStore rewards();

    /**
     * Closes the backend, after waiting a limited time for the work already
     * asked for.
     */
    void shutdown();
}
