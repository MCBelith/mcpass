package io.github.mcbelith.mcpass.common.reward;

import io.github.mcbelith.mcpass.api.model.RewardSlot;
import io.github.mcengine.mclibs.api.account.Account;

import java.util.Map;
import java.util.concurrent.CompletableFuture;

/** Reaches the inventory of an account, implemented by the bukkit module. */
public interface RewardHands {

    /** What came of handing out a reward. */
    enum Given {
        /** The account has it. */
        YES,
        /** The inventory has no free slot. */
        NO_ROOM,
        /** The player left. */
        NOT_ONLINE
    }

    /** Answers whether there is an item at this place of a pass. */
    CompletableFuture<Boolean> exists(String passId, RewardSlot slot);

    /** Takes plain items, all of them or none; false when one is missing or the player left. */
    CompletableFuture<Boolean> take(Account account, Map<String, Integer> items);

    /** Puts a copy of a reward in the inventory. */
    CompletableFuture<Given> give(Account account, String passId, RewardSlot slot);
}
