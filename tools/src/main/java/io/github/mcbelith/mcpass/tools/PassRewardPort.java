package io.github.mcbelith.mcpass.tools;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/**
 * What the commands and the AI tools do with the rewards of passes, implemented by the bukkit module. Each future holds the
 * answer for the person who asked; a refusal starts with {@code Error:}. A player is null when nobody in the game asked.
 */
public interface PassRewardPort {

    /**
     * Changes a pass.
     * @param passId The pass id.
     * @param changes The new values of {@code name}, {@code head_texture}, {@code starts}, {@code ends} and {@code cost}; what
     *                is not there stays.
     */
    CompletableFuture<String> edit(String passId, Map<String, String> changes);

    /** Creates a pass with the same values, with the items of the player when they are wanted, and with items by name. */
    CompletableFuture<String> create(UUID player, String passId, Map<String, String> values, boolean fromInventory,
                                     List<String> items);

    /**
     * Adds rewards by name at free places.
     * @param page The page, 0 for the last one, or a new one when it is full.
     * @param items The items, each with its number in front or not, such as {@code 44=diamond:5}.
     * @param cost What each costs; blank for the cost of the pass.
     */
    CompletableFuture<String> add(UUID player, String passId, int page, List<String> items, String cost);

    /** Lists the items of plugins and of the player's inventory that a reward can be. */
    CompletableFuture<String> listItems(UUID player);

    /** Tells what is on a page of a pass, what it costs, when the pass runs and how far the player is. */
    CompletableFuture<String> read(UUID player, String passId, int page);

    /** Copies the items at 10 to 16 and 18 to 44 of the player's inventory to a page, 0 for a new one. */
    CompletableFuture<String> capture(UUID player, String passId, int page);

    /** Changes rewards: the cost, the item, or both. Blank leaves one as it is. */
    CompletableFuture<String> editReward(UUID player, String passId, int page, String numbers, String cost, String item);

    /** Deletes a pass for everybody. */
    CompletableFuture<String> delete(String passId);

    /** Unlocks a reward of the player's active pass. */
    CompletableFuture<String> unlock(UUID player, int page, int number);
}
