package io.github.mcbelith.mcpass.common.reward;

import io.github.mcbelith.mcpass.api.model.RewardSlot;

import java.util.List;
import java.util.TreeSet;

/** Reads which rewards of a page a person means. */
public final class RewardNumbers {

    private RewardNumbers() {
    }

    /**
     * Reads numbers such as {@code 10}, {@code 10,12}, {@code 18-44} or {@code all}. A range leaves the numbers out that no
     * reward has.
     * @param text The numbers.
     * @return The numbers in order, without repeats.
     * @throws IllegalArgumentException When a number is not one of a reward, with a message for the person who wrote it.
     */
    public static List<Integer> parse(String text) {
        String normal = text == null ? "" : text.replace(" ", "");
        if (normal.equalsIgnoreCase("all")) {
            return RewardSlot.NUMBERS;
        }
        TreeSet<Integer> numbers = new TreeSet<>();
        for (String part : normal.split(",")) {
            if (!part.matches("[0-9]{2}(-[0-9]{2})?")) {
                throw refused();
            }
            int first = Integer.parseInt(part.substring(0, 2));
            int last = Integer.parseInt(part.substring(part.length() - 2));
            if (!RewardSlot.isNumber(first) || !RewardSlot.isNumber(last) || last < first) {
                throw refused();
            }
            RewardSlot.NUMBERS.stream().filter(number -> number >= first && number <= last).forEach(numbers::add);
        }
        return List.copyOf(numbers);
    }

    private static IllegalArgumentException refused() {
        return new IllegalArgumentException(
            "A reward number is 10 to 16 or 18 to 44. Write one, several such as 10,12, a range such as 18-44, or all.");
    }
}
