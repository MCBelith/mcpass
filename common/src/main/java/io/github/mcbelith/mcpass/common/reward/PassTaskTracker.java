package io.github.mcbelith.mcpass.common.reward;

import io.github.mcbelith.mcpass.api.db.IMCPassDB;
import io.github.mcbelith.mcpass.api.db.PassRewardStore;
import io.github.mcbelith.mcpass.api.model.MCPass;
import io.github.mcbelith.mcpass.api.model.PassSeason;
import io.github.mcengine.mclibs.api.account.Account;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Counts what accounts do for their active pass. Counting happens in memory and never waits; the sums are saved now and then.
 * Only what a reward of the pass asks for is counted, and only while the pass runs.
 */
public final class PassTaskTracker {

    private static final Logger LOGGER = Logger.getLogger(PassTaskTracker.class.getName());
    private static final long CLOSE_SECONDS = 10;

    /** What one account does now. Its own lock guards the sums. */
    private static final class Counted {

        private final String passId;
        private final PassSeason season;
        private final Set<PassTask> tasks;
        private final Map<String, Long> sums = new HashMap<>();

        private Counted(String passId, PassSeason season, Set<PassTask> tasks) {
            this.passId = passId;
            this.season = season;
            this.tasks = tasks;
        }

        private void count(TaskType type, String target, long amount) {
            // Most actions count for no task, so the clock is read last.
            List<PassTask> meant = tasks.stream().filter(task -> task.counts(type, target)).toList();
            if (!meant.isEmpty() && season.isRunning()) {
                add(meant.stream().collect(Collectors.toMap(PassTask::key, task -> amount)));
            }
        }

        private synchronized void add(Map<String, Long> amounts) {
            amounts.forEach((task, amount) -> sums.merge(task, amount, Long::sum));
        }

        private synchronized Map<String, Long> takeSums() {
            Map<String, Long> taken = Map.copyOf(sums);
            sums.clear();
            return taken;
        }
    }

    private final IMCPassDB passes;
    private final PassSeasons seasons;
    private final PassRewardStore store;
    private final Set<Account> online = ConcurrentHashMap.newKeySet();
    private final Map<Account, Counted> accounts = new ConcurrentHashMap<>();

    /**
     * Creates the tracker.
     * @param passes Names the active pass.
     * @param seasons Tells when a pass runs.
     * @param store Names the tasks and keeps the sums.
     */
    public PassTaskTracker(IMCPassDB passes, PassSeasons seasons, PassRewardStore store) {
        this.passes = passes;
        this.seasons = seasons;
        this.store = store;
    }

    /**
     * Starts to count for an account that came online.
     * @param account The account.
     * @return Completes when it counts.
     */
    public CompletableFuture<Void> track(Account account) {
        online.add(account);
        return reload(account);
    }

    /**
     * Reads the active pass and its tasks again, because one of them changed. An account that is not online is left alone.
     * @param account The account.
     * @return Completes when it counts.
     */
    public CompletableFuture<Void> reload(Account account) {
        if (!online.contains(account)) {
            return CompletableFuture.completedFuture(null);
        }
        return passes.getActivePass(account).thenCompose(active -> active.filter(pass -> !pass.hasEnded()).isEmpty()
            ? replace(account, null) : tasks(active.get()).thenCompose(counted -> replace(account, counted)));
    }

    /** Reads everything again for every account, because another server may have changed it. */
    public CompletableFuture<Void> reloadAll() {
        return CompletableFuture.allOf(online.stream().map(this::reload).toArray(CompletableFuture[]::new));
    }

    private CompletableFuture<Counted> tasks(MCPass pass) {
        return seasons.of(pass.getMcpassId()).thenCombine(store.getCosts(pass.getMcpassId()), (season, costs) ->
            new Counted(pass.getMcpassId(), season, Stream.concat(costs.values().stream(), Stream.of(season.cost()))
                .flatMap(cost -> RewardCost.parse(cost).tasks().keySet().stream()).collect(Collectors.toUnmodifiableSet())));
    }

    /** Saves what the last pass counted before the next one takes its place. */
    private CompletableFuture<Void> replace(Account account, Counted next) {
        // The account may have left while its pass was read.
        Counted last = next == null || !online.contains(account) ? accounts.remove(account) : accounts.put(account, next);
        return last == null ? CompletableFuture.completedFuture(null) : save(account, last);
    }

    /**
     * Loads every account again that has this pass active, because a cost of it changed.
     * @param passId The pass id in lower case.
     * @return Completes when they count.
     */
    public CompletableFuture<Void> reload(String passId) {
        return CompletableFuture.allOf(accounts.entrySet().stream().filter(entry -> entry.getValue().passId.equals(passId))
            .map(entry -> reload(entry.getKey())).toArray(CompletableFuture[]::new));
    }

    /**
     * Counts something an account did. Any thread may call it.
     * @param account The account.
     * @param type What it did.
     * @param target The name of what it did it to, in lower case, blank when the type has none.
     * @param amount How often.
     */
    public void count(Account account, TaskType type, String target, long amount) {
        Counted counted = accounts.get(account);
        if (counted != null && amount > 0) {
            counted.count(type, target, amount);
        }
    }

    /**
     * Saves what an account did since the last save.
     * @param account The account.
     * @return Completes when stored. What could not be stored is saved with the next sums.
     */
    public CompletableFuture<Void> flush(Account account) {
        Counted counted = accounts.get(account);
        return counted == null ? CompletableFuture.completedFuture(null) : save(account, counted);
    }

    /**
     * Saves what every account did.
     * @return Completes when stored.
     */
    public CompletableFuture<Void> flushAll() {
        return CompletableFuture.allOf(accounts.keySet().stream().map(this::flush).toArray(CompletableFuture[]::new));
    }

    /**
     * Stops counting for an account that left.
     * @param account The account.
     * @return Completes when its sums are stored.
     */
    public CompletableFuture<Void> unload(Account account) {
        online.remove(account);
        return replace(account, null);
    }

    /** Drops what was counted for a pass that is being deleted. */
    void forget(String passId) {
        accounts.values().removeIf(counted -> counted.passId.equals(passId));
    }

    /** Saves everything and waits up to ten seconds for it. Call it before the storage closes. */
    public void close() {
        flushAll().completeOnTimeout(null, CLOSE_SECONDS, TimeUnit.SECONDS).join();
    }

    private CompletableFuture<Void> save(Account account, Counted counted) {
        Map<String, Long> sums = counted.takeSums();
        if (sums.isEmpty()) {
            return CompletableFuture.completedFuture(null);
        }
        return store.addProgress(account, counted.passId, sums).exceptionally(error -> {
            LOGGER.log(Level.WARNING, "Could not save what " + account + " did for the pass " + counted.passId, error);
            counted.add(sums);
            return null;
        });
    }
}
