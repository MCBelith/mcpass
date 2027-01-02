package io.github.mcbelith.mcpass.api.db;

import io.github.mcbelith.mcpass.api.model.PassSeason;
import io.github.mcbelith.mcpass.api.model.RewardSlot;
import io.github.mcengine.mclibs.api.account.Account;

import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;

/**
 * What a storage keeps about the rewards of passes: when a pass runs, what its rewards cost, who unlocked them and what
 * each account did. The items themselves are the pages of {@link IMCPassDB}. Every call is asynchronous, and one that did
 * not work fails its future. Pass ids are in lower case.
 */
public interface PassRewardStore {

    /** Creates the tables. Call it after {@link IMCPassDB#initializeSchema()}, whose tables they refer to. */
    CompletableFuture<Void> initializeRewards();

    /** Sets when a pass runs and what its rewards cost by default. */
    CompletableFuture<Void> saveSeason(String passId, PassSeason season);

    /** Reads what {@link #saveSeason} stored; empty when it was never called for the pass. */
    CompletableFuture<Optional<PassSeason>> getSeason(String passId);

    /** Gives one reward a cost of its own; null takes it away, so that the cost of the pass counts. */
    CompletableFuture<Void> saveCost(String passId, RewardSlot slot, String cost);

    /** Reads the costs of the rewards that have one of their own. */
    CompletableFuture<Map<RewardSlot, String>> getCosts(String passId);

    /** Unlocks a reward; false when the account unlocked it before, so that it is never paid twice. */
    CompletableFuture<Boolean> claimReward(Account account, String passId, RewardSlot slot);

    /** Locks a reward again, because it could not be paid. */
    CompletableFuture<Void> releaseReward(Account account, String passId, RewardSlot slot);

    /** Marks an unlocked reward as handed out or not; false when it was marked so already. */
    CompletableFuture<Boolean> collectReward(Account account, String passId, RewardSlot slot, boolean collected);

    /** Reads the unlocked rewards, each with whether the account has its item already. */
    CompletableFuture<Map<RewardSlot, Boolean>> getRewards(Account account, String passId);

    /** Takes points of a pass; false, and nothing is taken, when there are not enough. */
    CompletableFuture<Boolean> takePoints(Account account, String passId, int points);

    /** Adds to what an account did for a pass, such as {@code kill:zombie} with 3. */
    CompletableFuture<Void> addProgress(Account account, String passId, Map<String, Long> amounts);

    /** Reads what an account did for a pass. */
    CompletableFuture<Map<String, Long>> getProgress(Account account, String passId);

    /** Deletes a pass with its items, costs, rewards and progress, also from the accounts that own it. */
    CompletableFuture<Void> deletePass(String passId);
}
