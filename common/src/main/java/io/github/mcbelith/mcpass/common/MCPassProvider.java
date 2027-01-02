package io.github.mcbelith.mcpass.common;

import io.github.mcbelith.mcpass.api.db.IMCPassDB;
import io.github.mcbelith.mcpass.api.model.MCPass;
import io.github.mcbelith.mcpass.api.model.MCPassDefinition;
import io.github.mcbelith.mcpass.api.model.PassSeason;
import io.github.mcbelith.mcpass.api.model.RewardSlot;
import io.github.mcbelith.mcpass.common.level.LevelPurchase;
import io.github.mcbelith.mcpass.common.level.PassLevelService;
import io.github.mcbelith.mcpass.common.reward.PassCatalog;
import io.github.mcbelith.mcpass.common.reward.PassRewardService;
import io.github.mcbelith.mcpass.common.reward.PassRewards;
import io.github.mcbelith.mcpass.common.reward.PassTaskTracker;
import io.github.mcbelith.mcpass.common.reward.RewardResult;
import io.github.mcbelith.mcpass.common.reward.TaskType;
import io.github.mcengine.mclibs.api.account.Account;

import java.time.Instant;
import java.util.Collection;
import java.util.Map;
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
    private final PassRewardService rewards;
    private final PassCatalog catalog;
    private final PassActivation activation;
    private final PassTaskTracker tracker;

    /**
     * MCPass builds the only provider. Other plugins load it from the {@code ServicesManager}.
     * @param database The storage backend.
     * @param levels The level sales.
     * @param rewards Unlocks rewards.
     * @param catalog Changes when passes run and what they cost.
     * @param activation Switches the active pass.
     * @param tracker Counts what accounts do for their active pass.
     */
    public MCPassProvider(IMCPassDB database, PassLevelService levels, PassRewardService rewards, PassCatalog catalog,
                          PassActivation activation, PassTaskTracker tracker) {
        this.database = Objects.requireNonNull(database, "database");
        this.levels = Objects.requireNonNull(levels, "levels");
        this.rewards = Objects.requireNonNull(rewards, "rewards");
        this.catalog = Objects.requireNonNull(catalog, "catalog");
        this.activation = Objects.requireNonNull(activation, "activation");
        this.tracker = Objects.requireNonNull(tracker, "tracker");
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
        return activation.activate(account, PassCodes.lower(mcpassId));
    }

    /**
     * Deactivates every pass of an account.
     * @param account The owning account, not null.
     * @return Completes when cleared.
     */
    public CompletableFuture<Void> clearActivePass(Account account) {
        return activation.clear(account);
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

    /**
     * Reads the rewards of a pass as an account sees them: costs, what is unlocked and what it did so far.
     * @param account The account, which does not have to own the pass.
     * @param passId The pass id, in any case.
     * @return The rewards. The items are the pages of {@link #getPassItems}.
     */
    public CompletableFuture<PassRewards> getRewards(Account account, String passId) {
        return rewards.read(account, PassCodes.lower(passId));
    }

    /**
     * Unlocks a reward of the active pass for a player, takes what it costs and hands it out. A reward that is paid already is
     * only handed out. One reward runs at a time for an account.
     * @param account The account of a player who is online.
     * @param passId The pass id, in any case.
     * @param slot The place of the reward.
     * @return The outcome, told by its status. The future itself does not fail.
     */
    public CompletableFuture<RewardResult> unlockReward(Account account, String passId, RewardSlot slot) {
        return rewards.unlock(account, PassCodes.lower(passId), slot);
    }

    /**
     * Counts something an account did that only your plugin knows, for a cost such as {@code task:boss_fight:3}. MCPass counts
     * the other types itself. It counts only while the account is online and its active pass asks for it.
     * @param account The account.
     * @param type The type, {@link TaskType#TASK} for your own.
     * @param target The name after the type, in any case.
     * @param amount How often, at least 1.
     */
    public void countTask(Account account, TaskType type, String target, long amount) {
        tracker.count(account, type, target, amount);
    }

    /**
     * Reads when a pass runs and what its rewards cost by default.
     * @param passId The pass id, in any case.
     * @return The season. When nobody set one, it is always open and costs what the settings say.
     */
    public CompletableFuture<PassSeason> getPassSeason(String passId) {
        return catalog.season(PassCodes.lower(passId));
    }

    /**
     * Sets when a pass runs and what its rewards cost by default.
     * @param passId The pass id, in any case.
     * @param season The start, the end and the cost.
     * @return Completes when stored. Fails with {@link IllegalArgumentException} when the pass is unknown, the cost is not
     *         understood or the end is not after the start.
     */
    public CompletableFuture<Void> savePassSeason(String passId, PassSeason season) {
        return catalog.saveSeason(PassCodes.lower(passId), season);
    }

    /**
     * Reads the costs of the rewards that have one of their own.
     * @param passId The pass id, in any case.
     * @return The costs by place.
     */
    public CompletableFuture<Map<RewardSlot, String>> getRewardCosts(String passId) {
        return catalog.costs(PassCodes.lower(passId));
    }

    /**
     * Gives rewards a cost of their own.
     * @param passId The pass id, in any case.
     * @param slots The places.
     * @param cost The cost, such as {@code points:1000 item:iron_ingot:22 kill:zombie:10}, {@code free} for nothing, or null to
     *             use the cost of the pass again.
     * @return Completes when stored. Fails with {@link IllegalArgumentException} for an unknown pass or cost.
     */
    public CompletableFuture<Void> saveRewardCost(String passId, Collection<RewardSlot> slots, String cost) {
        return catalog.saveCost(PassCodes.lower(passId), slots, cost);
    }

    /**
     * Deletes a pass with its rewards, and takes it from every account that owns it. This cannot be undone.
     * @param passId The pass id, in any case.
     * @return Completes when deleted. Fails with {@link IllegalArgumentException} for an unknown pass.
     */
    public CompletableFuture<Void> deletePass(String passId) {
        return catalog.delete(PassCodes.lower(passId));
    }
}
