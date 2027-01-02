package io.github.mcbelith.mcpass.common.reward;

import java.util.Arrays;
import java.util.Locale;

/**
 * Something to do for a reward, without how often.
 *
 * @param type What to do.
 * @param target What to do it to: names divided by {@code |}, {@code any}, or blank when the type has none.
 */
public record PassTask(TaskType type, String target) {

    /** Matches everything of a type. */
    public static final String ANY = "any";

    /** {@return the name its progress is stored under, which is also how a cost writes it} */
    public String key() {
        return target.isEmpty() ? type.code() : type.code() + ":" + target;
    }

    /**
     * @param done What was done.
     * @param to The name of what it was done to, in lower case.
     * @return Whether it counts for this task.
     */
    boolean counts(TaskType done, String to) {
        return type == done && (target.isEmpty() || target.equals(ANY)
            || Arrays.asList(target.split("\\|")).contains(to.toLowerCase(Locale.ROOT)));
    }

    /** {@return the task as a player reads it, without the amount} */
    String shown() {
        return target.isEmpty() ? type.verb()
            : type.verb() + " " + target.replace("|", " or ").replace('_', ' ');
    }
}
