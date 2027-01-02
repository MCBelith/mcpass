package io.github.mcbelith.mcpass.bukkit.reward;

import io.github.mcbelith.mcpass.api.model.RewardSlot;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;

/** Chooses where new rewards go on a page. */
final class RewardPlaces {

    private RewardPlaces() {
    }

    /**
     * Chooses a place for each reward.
     * @param taken The numbers that hold a reward.
     * @param wanted For each reward its number, or 0 for the next free one.
     * @return The numbers in the same order; empty when one is taken or the page has too little room.
     */
    static Optional<List<Integer>> choose(Set<Integer> taken, List<Integer> wanted) {
        Set<Integer> free = new TreeSet<>(RewardSlot.NUMBERS);
        free.removeAll(taken);
        for (int number : wanted) {
            if (number != 0 && !free.remove(number)) {
                return Optional.empty();
            }
        }
        List<Integer> next = new ArrayList<>(free);
        List<Integer> chosen = new ArrayList<>();
        for (int number : wanted) {
            if (number == 0 && next.isEmpty()) {
                return Optional.empty();
            }
            chosen.add(number == 0 ? next.removeFirst() : number);
        }
        return Optional.of(chosen);
    }
}
