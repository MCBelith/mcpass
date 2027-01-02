package io.github.mcbelith.mcpass.common;

import io.github.mcbelith.mcpass.api.db.IMCPassDB;
import io.github.mcbelith.mcpass.api.model.MCPass;
import io.github.mcbelith.mcpass.api.model.MCPassDefinition;
import io.github.mcbelith.mcpass.common.level.LevelPurchase;
import io.github.mcbelith.mcpass.common.level.PassLevelService;
import io.github.mcengine.mclibs.api.account.Account;

import java.time.Instant;
import java.util.Collection;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;

/**
 * The whole API of MCPass, for other plugins and for MCPass's own commands, menus,
 * listeners and AI tools. The plugin registers it with Bukkit's {@code ServicesManager}
 * under this class when it enables and unregisters it when it disables.
 *
 * <p>This file only declares and documents the API: each function makes one call
 * to the class that does the work.</p>
 *
 * <p>Every function may be called on any thread, a game thread included, and none
 * blocks. A future completes on a storage thread (the payment of
 * {@link #buyNextLevel} may complete it on an MCEconomy thread), so go back through
 * a scheduler before you touch a player or a world. A future fails when storage did
 * not work, so an empty answer always means that there is nothing.</p>
 *
 * <p>MCPass itself uses {@code player} accounts; another plugin may give passes to
 * any account type MCLibs accepts. No argument may be {@code null} unless its
 * description says so.</p>
 */
public final class MCPassProvider {

    private final IMCPassDB database;
    private final PassLevelService levels;

    /**
     * MCPass builds the only provider. Other plugins load it from the {@code ServicesManager}.
     * @param database The storage backend.
     * @param levels The level sales.
     */
    public MCPassProvider(IMCPassDB database, PassLevelService levels) {
        this.database = Objects.requireNonNull(database, "database");
        this.levels = Objects.requireNonNull(levels, "levels");
    }

    /**
     * Gives an account a pass. It starts inactive with 0 points, level 0 and no expiry.
     * A pass the account already owns is left alone.
     * @param account The owning account, not null.
     * @param mcpassId The pass id, in any case.
     * @return Completes when stored.
     */
    public CompletableFuture<Void> createPass(Account account, String mcpassId) {
        return database.createPass(account, PassCodes.lower(mcpassId));
    }

    /**
     * Reads one pass of an account.
     * @param account The owning account, not null.
     * @param mcpassId The pass id, in any case.
     * @return The pass, or empty when the account does not own it.
     */
    public CompletableFuture<Optional<MCPass>> getPass(Account account, String mcpassId) {
        return database.getPass(account, PassCodes.lower(mcpassId));
    }

    /**
     * Reads every pass of an account.
     * @param account The owning account, not null.
     * @return The passes, empty when the account owns none.
     */
    public CompletableFuture<Collection<MCPass>> getPasses(Account account) {
        return database.getPasses(account);
    }

    /**
     * Reads the one active pass of an account.
     * @param account The owning account, not null.
     * @return The active pass, or empty.
     */
    public CompletableFuture<Optional<MCPass>> getActivePass(Account account) {
        return database.getActivePass(account);
    }

    /**
     * Asks whether an account owns a pass.
     * @param account The owning account, not null.
     * @param mcpassId The pass id, in any case.
     * @return True when the account owns it.
     */
    public CompletableFuture<Boolean> hasPass(Account account, String mcpassId) {
        return database.hasPass(account, PassCodes.lower(mcpassId));
    }

    /**
     * Makes one pass the active pass and deactivates every other pass of the account.
     * The account is given the pass first when it does not own it.
     * @param account The owning account, not null.
     * @param mcpassId The pass id, in any case.
     * @return Completes when switched. Fails with a {@link PassEndedException} when the pass has
     *         ended; the active pass then stays as it was.
     */
    public CompletableFuture<Void> setActivePass(Account account, String mcpassId) {
        return PassActivation.activate(database, account, PassCodes.lower(mcpassId));
    }

    /**
     * Deactivates every pass of an account.
     * @param account The owning account, not null.
     * @return Completes when cleared.
     */
    public CompletableFuture<Void> clearActivePass(Account account) {
        return database.clearActivePass(account);
    }

    /**
     * Adds points to a pass, or takes them with a negative amount. The total never goes below 0.
     * A pass the account does not own is not changed.
     * @param account The owning account, not null.
     * @param mcpassId The pass id, in any case.
     * @param amount The signed number of points.
     * @return Completes when stored.
     */
    public CompletableFuture<Void> addPoints(Account account, String mcpassId, int amount) {
        return database.addPoints(account, PassCodes.lower(mcpassId), amount);
    }

    /**
     * Sets the points of a pass to an exact value. A pass the account does not own is not changed.
     * @param account The owning account, not null.
     * @param mcpassId The pass id, in any case.
     * @param points The new total.
     * @return Completes when stored.
     */
    public CompletableFuture<Void> setPoints(Account account, String mcpassId, int points) {
        return database.setPoints(account, PassCodes.lower(mcpassId), points);
    }

    /**
     * Sets when a pass expires. A pass the account does not own is not changed.
     * @param account The owning account, not null.
     * @param mcpassId The pass id, in any case.
     * @param timeEnd The expiry, or null for a pass that never expires.
     * @return Completes when stored.
     */
    public CompletableFuture<Void> setTimeEnd(Account account, String mcpassId, Instant timeEnd) {
        return database.setTimeEnd(account, PassCodes.lower(mcpassId), timeEnd);
    }

    /**
     * Moves a pass to a level only when it is still at the expected one. Takes no money;
     * to sell a level use {@link #buyNextLevel}.
     * @param account The owning account, not null.
     * @param mcpassId The pass id, in any case.
     * @param expected The level the pass must be at.
     * @param next The level to set.
     * @return True when the level changed.
     */
    public CompletableFuture<Boolean> compareAndSetLevel(Account account, String mcpassId, int expected, int next) {
        return database.compareAndSetLevel(account, PassCodes.lower(mcpassId), expected, next);
    }

    /**
     * Tells what the next level of the active pass costs, without buying it.
     * @param account The owning account, not null.
     * @return {@link LevelPurchase.Status#FOR_SALE} with the price, or why no level can be bought.
     */
    public CompletableFuture<LevelPurchase> describeLevel(Account account) {
        return levels.describe(account);
    }

    /**
     * Buys the next level of the active pass with the MCEconomy currency of that pass. One purchase
     * runs at a time for an account. The level is claimed first and set back when the payment fails.
     * @param account The owning account, not null.
     * @return The outcome, told by its status. The future itself does not fail.
     */
    public CompletableFuture<LevelPurchase> buyNextLevel(Account account) {
        return levels.buyNextLevel(account);
    }

    /**
     * Asks whether MCEconomy can take a level payment now. Answers at once and reads no storage.
     * @return True when MCEconomy is running.
     */
    public boolean isEconomyAvailable() {
        return levels.isEconomyAvailable();
    }

    /**
     * Asks whether MCEconomy has a currency. Answers at once and reads no storage.
     * @param currency The currency code, lower-case.
     * @return False also when MCEconomy is not running.
     */
    public boolean hasCurrency(String currency) {
        return levels.hasCurrency(currency);
    }

    /**
     * Creates a pass definition or replaces its head texture.
     * @param passId The pass id, in any case.
     * @param headTexture The Base64 texture value, or blank for a plain head.
     * @return Completes when stored.
     */
    public CompletableFuture<Void> savePassDefinition(String passId, String headTexture) {
        return database.savePassDefinition(PassCodes.lower(passId), headTexture);
    }

    /**
     * Reads one pass definition.
     * @param passId The pass id, in any case.
     * @return The definition, or empty.
     */
    public CompletableFuture<Optional<MCPassDefinition>> getPassDefinition(String passId) {
        return database.getPassDefinition(PassCodes.lower(passId));
    }

    /**
     * Reads every pass definition.
     * @return The definitions, empty when there are none.
     */
    public CompletableFuture<Collection<MCPassDefinition>> getPassDefinitions() {
        return database.getPassDefinitions();
    }

    /**
     * Changes the name players see for a pass. The id, which players' passes and items
     * refer to, stays as it is. An unknown id changes nothing.
     * @param passId The pass id, in any case.
     * @param name The new display name, not blank, at most 64 characters.
     * @return Completes when stored.
     */
    public CompletableFuture<Void> renamePass(String passId, String name) {
        return database.renamePass(PassCodes.lower(passId), name);
    }

    /**
     * Sets what a pass sells levels for. It does not create the pass definition.
     * @param passId The pass id, in any case.
     * @param currency The MCEconomy currency code, or blank to stop selling levels.
     * @param levelCost The price of one level, at least 1 with a currency.
     * @param maxLevel The level cap, at least 1 with a currency.
     * @return Completes when stored. Fails with {@link IllegalArgumentException} for a reserved or
     *         malformed currency, or a cost or cap below 1.
     */
    public CompletableFuture<Void> savePassCurrency(String passId, String currency, long levelCost, int maxLevel) {
        return PassCurrencySaver.save(database, PassCodes.lower(passId), currency, levelCost, maxLevel);
    }

    /**
     * Stores one page of the editor items of a pass.
     * @param passId The pass id, in any case.
     * @param page The page number, starting at 1.
     * @param contentsBase64 The page in the format of the MCPass editor.
     * @return Completes when stored.
     */
    public CompletableFuture<Void> savePassItems(String passId, int page, String contentsBase64) {
        return database.savePassItems(PassCodes.lower(passId), page, contentsBase64);
    }

    /**
     * Reads one page of the editor items of a pass.
     * @param passId The pass id, in any case.
     * @param page The page number, starting at 1.
     * @return The Base64 page, or empty when never saved.
     */
    public CompletableFuture<Optional<String>> getPassItems(String passId, int page) {
        return database.getPassItems(PassCodes.lower(passId), page);
    }

    /**
     * Reads the highest saved editor page of a pass.
     * @param passId The pass id, in any case.
     * @return The page number, or 0 when no page is saved.
     */
    public CompletableFuture<Integer> getPassItemPageCount(String passId) {
        return database.getPassItemPageCount(PassCodes.lower(passId));
    }
}
