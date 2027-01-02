package io.github.mcbelith.mcpass.api.model;

import java.util.Comparator;
import java.util.List;
import java.util.stream.IntStream;

/**
 * The place of one reward of a pass.
 *
 * <p>The number is the slot of the reward in the menu, and the slot of the player inventory its item is copied from. 9 and
 * 17 hold the page buttons of MCRealm and MCMultiverse, so no reward is there.</p>
 *
 * @param page The page, from 1 and without an end.
 * @param number 10 to 16 or 18 to 44.
 */
public record RewardSlot(int page, int number) implements Comparable<RewardSlot> {

    /** Every number a page has, in order. */
    public static final List<Integer> NUMBERS =
        IntStream.rangeClosed(10, 44).filter(number -> number != 17).boxed().toList();

    /** Refuses a place that no page has. */
    public RewardSlot {
        if (page < 1 || !isNumber(number)) {
            throw new IllegalArgumentException("A reward is on page 1 or higher, with a number from 10 to 16 or 18 to 44.");
        }
    }

    /**
     * @param number A slot.
     * @return Whether a reward can be there.
     */
    public static boolean isNumber(int number) {
        return number >= 10 && number <= 44 && number != 17;
    }

    @Override
    public int compareTo(RewardSlot other) {
        return Comparator.comparingInt(RewardSlot::page).thenComparingInt(RewardSlot::number).compare(this, other);
    }
}
