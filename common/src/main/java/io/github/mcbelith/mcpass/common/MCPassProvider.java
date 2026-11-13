package io.github.mcbelith.mcpass.common;

import io.github.mcbelith.mcpass.api.PassProvider;
import io.github.mcbelith.mcpass.api.db.IMCPassDB;
import io.github.mcbelith.mcpass.api.model.Account;
import io.github.mcbelith.mcpass.api.model.MCPass;
import io.github.mcbelith.mcpass.api.model.MCPassDefinition;
import io.github.mcbelith.mcpass.api.model.PassCurrencies;

import java.time.Instant;
import java.util.Collection;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;

/**
 * Global provider for the MCPass API.
 *
 * <p>Acts as the central hub for every pass database operation, exposed as a
 * public static singleton and initialized by MCPass when its database comes up.
 * Consumers key everything by the owning {@link Account}.</p>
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
    public CompletableFuture<Void> createPass(Account account, String mcpassId) {
        return database.createPass(account, lower(mcpassId));
    }

    /** {@inheritDoc} */
    @Override
    public CompletableFuture<Optional<MCPass>> getPass(Account account, String mcpassId) {
        return database.getPass(account, lower(mcpassId));
    }

    /** {@inheritDoc} */
    @Override
    public CompletableFuture<Collection<MCPass>> getPasses(Account account) {
        return database.getPasses(account);
    }

    /** {@inheritDoc} */
    @Override
    public CompletableFuture<Optional<MCPass>> getActivePass(Account account) {
        return database.getActivePass(account);
    }

    /** {@inheritDoc} */
    @Override
    public CompletableFuture<Boolean> hasPass(Account account, String mcpassId) {
        return database.hasPass(account, lower(mcpassId));
    }

    /**
     * Makes one pass the account's active pass. The pass is created if the
     * account does not own it yet (ownership is idempotent), every other pass
     * the account owns is deactivated, and the RAM active-pass cache is
     * refreshed so hot-path lookups stay in sync.
     * @param account The owning account.
     * @param mcpassId The pass definition code to activate.
     * @return A CompletableFuture that completes when the switch is applied.
     */
    @Override
    public CompletableFuture<Void> setActivePass(Account account, String mcpassId) {
        String code = lower(mcpassId);
        return database.createPass(account, code)
            .thenCompose(v -> database.setActivePass(account, code))
            .thenRun(() -> MCPassManager.cacheActivePass(account, code));
    }

    /** {@inheritDoc} */
    @Override
    public CompletableFuture<Void> clearActivePass(Account account) {
        return database.clearActivePass(account)
            .thenRun(() -> MCPassManager.cacheActivePass(account, null));
    }

    /** {@inheritDoc} */
    @Override
    public CompletableFuture<Void> addPoints(Account account, String mcpassId, int amount) {
        return database.addPoints(account, lower(mcpassId), amount);
    }

    /** {@inheritDoc} */
    @Override
    public CompletableFuture<Void> setPoints(Account account, String mcpassId, int points) {
        return database.setPoints(account, lower(mcpassId), points);
    }

    /** {@inheritDoc} */
    @Override
    public CompletableFuture<Void> setTimeEnd(Account account, String mcpassId, Instant timeEnd) {
        return database.setTimeEnd(account, lower(mcpassId), timeEnd);
    }

    /**
     * Reads the RAM-cached active pass code for an account, if one is loaded.
     * Synchronous and RAM-only, so it is safe to call on hot paths.
     * @param account The owning account.
     * @return The cached active pass code, or empty when none is cached.
     */
    public Optional<String> getCachedActivePass(Account account) {
        return MCPassManager.getCachedActivePass(account);
    }

    // --- Pass definitions and editor item pages ---

    /**
     * Creates or updates a pass definition and its head texture. The pass id is
     * lower-cased so it matches the ownership pass codes.
     * @param passId The pass id.
     * @param headTexture The Base64 head texture value, or blank for a plain head.
     * @return A CompletableFuture that completes when the definition is saved.
     */
    public CompletableFuture<Void> savePassDefinition(String passId, String headTexture) {
        return database.savePassDefinition(lower(passId), headTexture);
    }

    /**
     * Retrieves a single pass definition by id.
     * @param passId The pass id.
     * @return A CompletableFuture containing the definition if it exists.
     */
    public CompletableFuture<Optional<MCPassDefinition>> getPassDefinition(String passId) {
        return database.getPassDefinition(lower(passId));
    }

    /**
     * Retrieves every pass definition, used to populate the editor selection menu.
     * @return A CompletableFuture containing all definitions.
     */
    public CompletableFuture<Collection<MCPassDefinition>> getPassDefinitions() {
        return database.getPassDefinitions();
    }

    /**
     * Saves one page of editor item contents for a pass.
     * @param passId The pass id.
     * @param page The one-based page index.
     * @param contentsBase64 The Base64-encoded item layout for the page.
     * @return A CompletableFuture that completes when the page is saved.
     */
    public CompletableFuture<Void> savePassItems(String passId, int page, String contentsBase64) {
        return database.savePassItems(lower(passId), page, contentsBase64);
    }

    /**
     * Retrieves one page of a pass's editor item contents.
     * @param passId The pass id.
     * @param page The one-based page index.
     * @return A CompletableFuture containing the Base64 contents if the page exists.
     */
    public CompletableFuture<Optional<String>> getPassItems(String passId, int page) {
        return database.getPassItems(lower(passId), page);
    }

    /**
     * Reports the highest saved page index for a pass, or {@code 0} when none.
     * @param passId The pass id.
     * @return A CompletableFuture with the highest saved page index.
     */
    public CompletableFuture<Integer> getPassItemPageCount(String passId) {
        return database.getPassItemPageCount(lower(passId));
    }

    /** {@inheritDoc} */
    @Override
    public CompletableFuture<Boolean> compareAndSetLevel(Account account, String mcpassId, int expected, int next) {
        return database.compareAndSetLevel(account, lower(mcpassId), expected, next);
    }

    /**
     * Sets the currency, price per level, and level cap a pass sells levels for.
     * A reserved currency (see {@link PassCurrencies#RESERVED}) is refused.
     * @param passId The pass id.
     * @param currency The MCEconomy currency code, or blank to stop selling levels.
     * @param levelCost The price of one level, at least 1 when a currency is set.
     * @param maxLevel The level cap, at least 1 when a currency is set.
     * @return A CompletableFuture that completes when saved, or exceptionally
     *         with {@link IllegalArgumentException} when the values are refused.
     */
    public CompletableFuture<Void> savePassCurrency(String passId, String currency, long levelCost, int maxLevel) {
        String code = PassCurrencies.normalize(currency);
        if (code.isEmpty()) {
            return database.savePassCurrency(lower(passId), "", 0L, 0);
        }
        if (!PassCurrencies.isAllowed(code)) {
            return CompletableFuture.failedFuture(new IllegalArgumentException(PassCurrencies.isReserved(code)
                ? "The currency " + code + " is reserved for the server economy"
                : "A currency code is lower-case letters, digits, and underscores"));
        }
        if (levelCost < 1 || maxLevel < 1) {
            return CompletableFuture.failedFuture(
                new IllegalArgumentException("The level cost and the level cap must be at least 1"));
        }
        return database.savePassCurrency(lower(passId), code, levelCost, maxLevel);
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
