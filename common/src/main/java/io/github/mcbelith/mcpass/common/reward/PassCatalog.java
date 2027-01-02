package io.github.mcbelith.mcpass.common.reward;

import io.github.mcbelith.mcpass.api.db.IMCPassDB;
import io.github.mcbelith.mcpass.api.db.PassRewardStore;
import io.github.mcbelith.mcpass.api.model.PassSeason;
import io.github.mcbelith.mcpass.api.model.RewardSlot;

import java.util.Collection;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.function.Supplier;

/** Changes when passes run and what their rewards cost, and deletes passes. Players who have the pass active count at once. */
public final class PassCatalog {

    private final IMCPassDB passes;
    private final PassRewardStore store;
    private final PassSeasons seasons;
    private final PassTaskTracker tracker;

    /**
     * Creates the catalog.
     * @param passes The pass storage.
     * @param store The reward storage.
     * @param seasons Reads when passes run.
     * @param tracker Hears about changed tasks.
     */
    public PassCatalog(IMCPassDB passes, PassRewardStore store, PassSeasons seasons, PassTaskTracker tracker) {
        this.passes = passes;
        this.store = store;
        this.seasons = seasons;
        this.tracker = tracker;
    }

    /** {@return when a pass runs and what its rewards cost, always open with the cost of the settings when nobody set it} */
    public CompletableFuture<PassSeason> season(String passId) {
        return seasons.of(passId);
    }

    /** {@return the costs of the rewards that have one of their own} */
    public CompletableFuture<Map<RewardSlot, String>> costs(String passId) {
        return store.getCosts(passId);
    }

    /**
     * Sets when a pass runs and what its rewards cost by default.
     * @return Completes when stored. Fails with {@link IllegalArgumentException} for an unknown pass, a cost that is not
     *         understood or an end that is not after the start.
     */
    public CompletableFuture<Void> saveSeason(String passId, PassSeason season) {
        return change(passId, () -> {
            if (season.starts() != null && season.ends() != null && !season.ends().isAfter(season.starts())) {
                throw new IllegalArgumentException("The pass has to end after it starts.");
            }
            PassSeason checked = new PassSeason(season.starts(), season.ends(), RewardCost.parse(season.cost()).toString());
            return store.saveSeason(passId, checked);
        });
    }

    /**
     * Gives rewards a cost of their own.
     * @param slots The places.
     * @param cost The cost, or null to use the cost of the pass again.
     * @return Completes when stored. Fails with {@link IllegalArgumentException} for an unknown pass or cost.
     */
    public CompletableFuture<Void> saveCost(String passId, Collection<RewardSlot> slots, String cost) {
        return change(passId, () -> {
            String checked = cost == null ? null : RewardCost.parse(cost).toString();
            return CompletableFuture.allOf(slots.stream().map(slot -> store.saveCost(passId, slot, checked))
                .toArray(CompletableFuture[]::new));
        });
    }

    /**
     * Deletes a pass for everybody, with its rewards and what players did for it.
     * @return Completes when deleted. Fails with {@link IllegalArgumentException} for an unknown pass.
     */
    public CompletableFuture<Void> delete(String passId) {
        return exists(passId).thenCompose(known -> {
            tracker.forget(passId);
            return store.deletePass(passId);
        });
    }

    private CompletableFuture<Void> change(String passId, Supplier<CompletableFuture<Void>> change) {
        return exists(passId).thenCompose(known -> change.get()).thenCompose(stored -> tracker.reload(passId));
    }

    private CompletableFuture<Void> exists(String passId) {
        return passes.getPassDefinition(passId).thenAccept(definition -> {
            if (definition.isEmpty()) {
                throw new IllegalArgumentException("There is no pass '" + passId + "'.");
            }
        });
    }
}
