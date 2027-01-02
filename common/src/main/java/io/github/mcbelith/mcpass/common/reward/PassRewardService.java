package io.github.mcbelith.mcpass.common.reward;

import io.github.mcbelith.mcpass.api.db.IMCPassDB;
import io.github.mcbelith.mcpass.api.db.PassRewardStore;
import io.github.mcbelith.mcpass.api.model.MCPass;
import io.github.mcbelith.mcpass.api.model.PassSeason;
import io.github.mcbelith.mcpass.api.model.RewardSlot;
import io.github.mcbelith.mcpass.common.reward.RewardResult.Status;
import io.github.mcengine.mclibs.api.account.Account;
import io.github.mcengine.mclibs.common.log.LogContext;
import io.github.mcengine.mclibs.common.log.LogDraft;
import io.github.mcengine.mclibs.common.log.PluginLog;

import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Unlocks rewards and hands them out.
 *
 * <p>One reward runs at a time for an account. It is claimed first, so that a second server finds it taken and nobody pays
 * twice, then paid, then handed out. When a part cannot be paid, the parts before it go back. A paid reward that does not fit
 * the inventory stays unlocked and is handed out on the next try.</p>
 */
public final class PassRewardService {

    private static final Logger LOGGER = Logger.getLogger(PassRewardService.class.getName());
    private static final long CLOSE_SECONDS = 10;

    private final IMCPassDB passes;
    private final PassRewardStore store;
    private final PassSeasons seasons;
    private final PassTaskTracker tracker;
    private final RewardPayment payment;
    private final RewardHands hands;
    private final PluginLog log;
    private final Map<Account, CompletableFuture<RewardResult>> running = new ConcurrentHashMap<>();

    /**
     * Creates the service.
     * @param passes The pass storage.
     * @param store The reward storage.
     * @param seasons Tells when a pass runs.
     * @param tracker Counts what the accounts do.
     * @param payment Takes what a reward costs.
     * @param hands Reaches the inventories.
     * @param log Where every try is written.
     */
    public PassRewardService(IMCPassDB passes, PassRewardStore store, PassSeasons seasons, PassTaskTracker tracker,
                             RewardPayment payment, RewardHands hands, PluginLog log) {
        this.passes = passes;
        this.store = store;
        this.seasons = seasons;
        this.tracker = tracker;
        this.payment = payment;
        this.hands = hands;
        this.log = log;
    }

    /**
     * Reads the rewards of a pass as an account sees them, with what it did until now.
     * @param account The account.
     * @param passId The pass id in lower case.
     * @return The rewards, also of a pass the account does not own.
     */
    public CompletableFuture<PassRewards> read(Account account, String passId) {
        // What was counted since the last save first, so that the progress is the one the player sees happen.
        return tracker.flush(account).thenCompose(saved -> {
            CompletableFuture<Optional<MCPass>> pass = passes.getPass(account, passId);
            CompletableFuture<PassSeason> season = seasons.of(passId);
            CompletableFuture<Map<RewardSlot, String>> costs = store.getCosts(passId);
            CompletableFuture<Map<RewardSlot, Boolean>> unlocked = store.getRewards(account, passId);
            CompletableFuture<Map<String, Long>> progress = store.getProgress(account, passId);
            return CompletableFuture.allOf(pass, season, costs, unlocked, progress).thenApply(all ->
                new PassRewards(passId, season.join(), costs.join(), unlocked.join(),
                    progress.join(), pass.join().map(MCPass::getPoints).orElse(0), pass.join().isPresent(),
                    pass.join().filter(owned -> owned.isActive() && !owned.hasEnded()).isPresent()));
        });
    }

    /**
     * Unlocks a reward of the active pass, pays for it and hands it out. One that is paid already is only handed out.
     * @param account The account.
     * @param passId The pass id in lower case.
     * @param slot The place of the reward.
     * @return The outcome; the future itself does not fail.
     */
    public CompletableFuture<RewardResult> unlock(Account account, String passId, RewardSlot slot) {
        CompletableFuture<RewardResult> answer = new CompletableFuture<>();
        if (running.putIfAbsent(account, answer) != null) {
            return CompletableFuture.completedFuture(RewardResult.of(Status.BUSY));
        }
        LogContext now = LogContext.current();
        CompletableFuture.completedFuture(account).thenCompose(who -> read(who, passId))
            .thenCompose(rewards -> unlock(account, rewards, slot)).exceptionally(error -> {
                LOGGER.log(Level.WARNING, "Unlocking a pass reward failed", error);
                return RewardResult.of(Status.FAILED);
            }).thenAccept(result -> {
                running.remove(account);
                now.run(() -> log.record(entry(account, passId, slot, result)));
                answer.complete(result);
            });
        return answer;
    }

    /** Waits up to ten seconds for the rewards that are on their way. Call it before the storage closes. */
    public void close() {
        CompletableFuture.allOf(running.values().toArray(CompletableFuture[]::new))
            .completeOnTimeout(null, CLOSE_SECONDS, TimeUnit.SECONDS).join();
    }

    private CompletableFuture<RewardResult> unlock(Account account, PassRewards rewards, RewardSlot slot) {
        Boolean collected = rewards.unlocked().get(slot);
        if (collected != null) {
            return collected ? done(Status.ALREADY_COLLECTED) : handOut(account, rewards.passId(), slot);
        }
        Status refusal = refusal(rewards);
        if (refusal != null) {
            return done(refusal);
        }
        RewardCost cost = rewards.cost(slot);
        return hands.exists(rewards.passId(), slot).thenCompose(exists -> {
            if (!exists) {
                return done(Status.NO_REWARD);
            }
            var missing = cost.missingTasks(rewards.progress());
            return missing.isEmpty() ? buy(account, rewards.passId(), slot, cost)
                : CompletableFuture.completedFuture(new RewardResult(Status.TASKS_MISSING, String.join(", ", missing)));
        });
    }

    private static Status refusal(PassRewards rewards) {
        if (!rewards.owned()) {
            return Status.NOT_OWNED;
        }
        if (rewards.season().isUpcoming()) {
            return Status.NOT_STARTED;
        }
        if (rewards.season().hasEnded()) {
            return Status.ENDED;
        }
        return rewards.active() ? null : Status.NOT_ACTIVE;
    }

    private CompletableFuture<RewardResult> buy(Account account, String passId, RewardSlot slot, RewardCost cost) {
        return store.claimReward(account, passId, slot).thenCompose(claimed -> claimed
            ? payment.take(account, passId, slot, cost)
                .exceptionally(error -> {
                    LOGGER.log(Level.WARNING, "A pass reward could not be paid", error);
                    return Optional.of(RewardResult.of(Status.FAILED));
                })
                .thenCompose(refused -> refused.isEmpty() ? handOut(account, passId, slot)
                    : store.releaseReward(account, passId, slot).thenApply(released -> refused.get()))
            : done(Status.BUSY));
    }

    /** Marks the reward first, so that two servers cannot both hand it out. */
    private CompletableFuture<RewardResult> handOut(Account account, String passId, RewardSlot slot) {
        return store.collectReward(account, passId, slot, true).thenCompose(marked -> marked
            ? hands.give(account, passId, slot).thenCompose(given -> given == RewardHands.Given.YES ? done(Status.COLLECTED)
                : store.collectReward(account, passId, slot, false).thenApply(back -> RewardResult.of(Status.UNLOCKED)))
            : done(Status.ALREADY_COLLECTED));
    }

    private static LogDraft entry(Account account, String passId, RewardSlot slot, RewardResult result) {
        boolean failed = result.status() == Status.FAILED;
        return LogDraft.activity("pass.reward_taken").account(account).with("pass", passId).with("page", slot.page())
            .with("number", slot.number()).with("result", result.isDone() ? "done" : failed ? "failed" : "refused")
            .with("reason", result.status() == Status.COLLECTED ? null : result.status().name().toLowerCase(Locale.ROOT));
    }

    private static CompletableFuture<RewardResult> done(Status status) {
        return CompletableFuture.completedFuture(RewardResult.of(status));
    }
}
