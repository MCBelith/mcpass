package io.github.mcbelith.mcpass.common.reward;

import io.github.mcbelith.mcpass.api.db.PassRewardStore;
import io.github.mcbelith.mcpass.api.model.PassSeason;

import java.util.concurrent.CompletableFuture;

/** Knows when a pass runs. One nobody set anything for is always open and costs what the settings say. */
public final class PassSeasons {

    private final PassRewardStore store;
    private final PassSeason unset;

    /**
     * @param store The reward storage.
     * @param defaultCost What a reward costs when neither it nor its pass has a cost.
     * @throws IllegalArgumentException When the cost is not understood.
     */
    public PassSeasons(PassRewardStore store, String defaultCost) {
        this.store = store;
        this.unset = new PassSeason(null, null, RewardCost.parse(defaultCost).toString());
    }

    /** {@return the season of a pass} */
    CompletableFuture<PassSeason> of(String passId) {
        return store.getSeason(passId).thenApply(season -> season.orElse(unset));
    }
}
