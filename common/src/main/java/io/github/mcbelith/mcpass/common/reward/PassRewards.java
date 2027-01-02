package io.github.mcbelith.mcpass.common.reward;

import io.github.mcbelith.mcpass.api.model.PassSeason;
import io.github.mcbelith.mcpass.api.model.RewardSlot;

import java.util.Map;

/**
 * The rewards of one pass as one account sees them.
 *
 * @param passId The pass id.
 * @param season When the pass runs.
 * @param costs The costs of the rewards that have one of their own.
 * @param unlocked The rewards the account unlocked, each with whether it has the item already.
 * @param progress What the account did, by the key of each task.
 * @param points The points the account has on the pass.
 * @param owned Whether the account owns the pass.
 * @param active Whether it is the active pass of the account.
 */
public record PassRewards(String passId, PassSeason season, Map<RewardSlot, String> costs,
                          Map<RewardSlot, Boolean> unlocked, Map<String, Long> progress, int points, boolean owned,
                          boolean active) {

    /**
     * Gets what a reward costs: its own cost, or else that of the pass.
     * @param slot The place of the reward.
     * @return The cost.
     */
    public RewardCost cost(RewardSlot slot) {
        return RewardCost.parse(costs.getOrDefault(slot, season.cost()));
    }
}
