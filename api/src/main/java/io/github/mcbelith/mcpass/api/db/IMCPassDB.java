package io.github.mcbelith.mcpass.api.db;

import io.github.mcbelith.mcpass.api.PassProvider;
import io.github.mcbelith.mcpass.api.model.MCPassDefinition;

import java.util.Collection;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;

/**
 * The storage contract every MCPass backend implements: SQLite, MySQL,
 * PostgreSQL, MongoDB and the central REST server.
 *
 * <p>It adds pass definitions and editor item pages, which belong to no
 * account, to the account operations of {@link PassProvider}. Every operation
 * is asynchronous.</p>
 *
 * <p><strong>Failure semantics.</strong> Reads resolve to their neutral
 * fallback (empty optional, empty collection, {@code false}) and writes complete
 * normally after logging, while {@link #createPass}, {@link #setActivePass},
 * and {@link #initializeSchema()} complete exceptionally so callers can
 * react.</p>
 */
public interface IMCPassDB extends PassProvider {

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
     * Gracefully shuts down the database connection pool or client.
     */
    void shutdown();
}
