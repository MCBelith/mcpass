package io.github.mcbelith.mcpass.common.reward;

import java.util.Locale;

/** What a player can do for a reward. */
public enum TaskType {

    /** Kills a mob or a player. */
    KILL("kill"),
    /** Breaks a block that no player placed. */
    MINE("mine"),
    /** Places a block. */
    PLACE("place"),
    /** Picks an item up that no player threw away. */
    COLLECT("collect"),
    /** Crafts an item. */
    CRAFT("craft"),
    /** Catches an item with a fishing rod. */
    FISH("catch"),
    /** Eats or drinks an item. */
    EAT("eat"),
    /** Walks into another chunk. */
    WALK_CHUNKS("walk into other chunks"),
    /** Is online for a minute. */
    PLAY_MINUTES("play minutes"),
    /** Something only another plugin counts, through the API. */
    TASK("task");

    private final String verb;

    TaskType(String verb) {
        this.verb = verb;
    }

    /** {@return the word in a cost} */
    public String code() {
        return name().toLowerCase(Locale.ROOT);
    }

    /** {@return what a player reads} */
    String verb() {
        return verb;
    }

    /** {@return whether it names what it is done to} */
    boolean hasTarget() {
        return this != WALK_CHUNKS && this != PLAY_MINUTES;
    }
}
