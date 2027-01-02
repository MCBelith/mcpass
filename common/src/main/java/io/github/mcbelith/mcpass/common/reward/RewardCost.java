package io.github.mcbelith.mcpass.common.reward;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Everything a reward costs. Points, currencies and items are taken; tasks must be done.
 *
 * <p>Commands, AI tools and the storage write it the same way, as parts divided by spaces or commas:
 * {@code points:1000 currency:star:5 item:iron_ingot:22 item:gold_block:30 kill:zombie:10 mine:iron_ore|deepslate_iron_ore:50
 * walk_chunks:250}. {@code free} is nothing.</p>
 *
 * @param points The points of the pass.
 * @param currencies The amount of each MCEconomy currency.
 * @param items The amount of each item.
 * @param tasks How often to do each task.
 */
public record RewardCost(int points, Map<String, Long> currencies, Map<String, Integer> items,
                         Map<PassTask, Long> tasks) {

    /** Nothing at all. */
    public static final RewardCost FREE = new RewardCost(0, Map.of(), Map.of(), Map.of());

    private static final int MAX_LENGTH = 2_000;
    private static final int MAX_KEY = 128;
    private static final String NAME = "[a-z0-9_.-]+";
    private static final String HELP = " Write parts such as points:1000, currency:star:5, item:iron_ingot:22, "
        + "kill:zombie:10, mine:iron_ore:50, collect:emerald:300 or walk_chunks:250, or free.";

    /**
     * Reads a cost.
     * @param text The parts, in any case; blank or {@code free} for nothing.
     * @return The cost. The same part twice adds up.
     * @throws IllegalArgumentException When a part is not understood, with a message for the person who wrote it.
     */
    public static RewardCost parse(String text) {
        String normal = text == null ? "" : text.toLowerCase(Locale.ROOT).replace("minecraft:", "").trim();
        if (normal.length() > MAX_LENGTH) {
            throw new IllegalArgumentException("A cost has at most " + MAX_LENGTH + " characters.");
        }
        long points = 0;
        Map<String, Long> currencies = new LinkedHashMap<>();
        Map<String, Integer> items = new LinkedHashMap<>();
        Map<PassTask, Long> tasks = new LinkedHashMap<>();
        for (String part : normal.split("[\\s,;]+")) {
            if (part.isEmpty() || part.equals("free")) {
                continue;
            }
            String[] words = part.split(":");
            long amount = amount(part, words[words.length - 1]);
            if (words[0].equals("points") && words.length == 2) {
                points += amount;
            } else if (words[0].equals("currency") && words.length == 3 && words[1].matches(NAME)) {
                currencies.merge(words[1], amount, Long::sum);
            } else if (words[0].equals("item") && words.length == 3 && words[1].matches(NAME)) {
                items.merge(words[1], (int) amount, Math::addExact);
            } else {
                tasks.merge(task(part, words), amount, Long::sum);
            }
        }
        if (points > Integer.MAX_VALUE) {
            throw new IllegalArgumentException("A reward costs at most " + Integer.MAX_VALUE + " points.");
        }
        return new RewardCost((int) points, Map.copyOf(currencies), Map.copyOf(items), Map.copyOf(tasks));
    }

    private static long amount(String part, String word) {
        if (!word.matches("[0-9]{1,9}") || Integer.parseInt(word) < 1) {
            throw new IllegalArgumentException("'" + part + "' does not end with an amount above 0." + HELP);
        }
        return Integer.parseInt(word);
    }

    private static PassTask task(String part, String[] words) {
        for (TaskType type : TaskType.values()) {
            if (type.code().equals(words[0]) && words.length == (type.hasTarget() ? 3 : 2)
                    && (!type.hasTarget() || words[1].matches(NAME + "(\\|" + NAME + ")*"))) {
                PassTask task = new PassTask(type, type.hasTarget() ? words[1] : "");
                if (task.key().length() > MAX_KEY) {
                    throw new IllegalArgumentException("'" + part + "' names too many things at once.");
                }
                return task;
            }
        }
        throw new IllegalArgumentException("'" + part + "' is not understood." + HELP);
    }

    /** {@return whether nothing is paid and nothing has to be done} */
    public boolean isFree() {
        return parts().isEmpty();
    }

    /**
     * @param progress What the account did.
     * @return The tasks that are not done, as lines such as {@code kill zombie 4/10}.
     */
    public List<String> missingTasks(Map<String, Long> progress) {
        return tasks.entrySet().stream().filter(task -> done(task.getKey(), progress) < task.getValue())
            .map(task -> taskLine(task, progress)).sorted().toList();
    }

    /**
     * Writes the cost for a player.
     * @param progress What the account did.
     * @return One line for each part, in a fixed order.
     */
    public List<String> lines(Map<String, Long> progress) {
        List<String> lines = new ArrayList<>();
        if (points > 0) {
            lines.add(points + " points");
        }
        currencies.entrySet().stream().sorted(Map.Entry.comparingByKey())
            .forEach(part -> lines.add(part.getValue() + " " + part.getKey()));
        items.entrySet().stream().sorted(Map.Entry.comparingByKey())
            .forEach(part -> lines.add(part.getValue() + "x " + part.getKey().replace('_', ' ')));
        tasks.entrySet().stream().map(task -> taskLine(task, progress)).sorted().forEach(lines::add);
        return lines;
    }

    private static String taskLine(Map.Entry<PassTask, Long> task, Map<String, Long> progress) {
        return task.getKey().shown() + " " + Math.min(done(task.getKey(), progress), task.getValue()) + "/" + task.getValue();
    }

    private static long done(PassTask task, Map<String, Long> progress) {
        return progress.getOrDefault(task.key(), 0L);
    }

    private List<String> parts() {
        List<String> parts = new ArrayList<>();
        if (points > 0) {
            parts.add("points:" + points);
        }
        currencies.forEach((code, amount) -> parts.add("currency:" + code + ":" + amount));
        items.forEach((item, amount) -> parts.add("item:" + item + ":" + amount));
        tasks.forEach((task, amount) -> parts.add(task.key() + ":" + amount));
        return parts.stream().sorted().toList();
    }

    /** {@return the cost the way {@link #parse} reads it} */
    @Override
    public String toString() {
        List<String> parts = parts();
        return parts.isEmpty() ? "free" : String.join(" ", parts);
    }
}
