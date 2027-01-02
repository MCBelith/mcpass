package io.github.mcbelith.mcpass.bukkit.gui;

import io.github.mcbelith.mcpass.common.reward.PassRewards;

import java.util.Set;

/** One page of the rewards of a pass. */
public final class RewardMenuHolder extends MenuHolder {

    final PassRewards rewards;
    /** The one-based page. */
    final int page;
    /** How many pages hold items. */
    final int pageCount;
    /** The numbers with an item. */
    final Set<Integer> numbers;

    RewardMenuHolder(PassRewards rewards, int page, int pageCount, Set<Integer> numbers) {
        this.rewards = rewards;
        this.page = page;
        this.pageCount = pageCount;
        this.numbers = numbers;
    }
}
