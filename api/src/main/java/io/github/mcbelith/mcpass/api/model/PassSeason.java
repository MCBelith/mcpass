package io.github.mcbelith.mcpass.api.model;

import java.time.Instant;

/**
 * When a pass runs, and what its rewards cost.
 *
 * @param starts When the first reward can be unlocked, null for no start.
 * @param ends When the last one can, null for a pass without an end.
 * @param cost What every reward without a cost of its own costs, blank for nothing.
 */
public record PassSeason(Instant starts, Instant ends, String cost) {

    /** A pass nobody set anything for: always open. */
    public static final PassSeason OPEN = new PassSeason(null, null, "");

    /** Reads a missing cost as none. */
    public PassSeason {
        cost = cost == null ? "" : cost;
    }

    /** {@return whether the pass has not begun} */
    public boolean isUpcoming() {
        return starts != null && Instant.now().isBefore(starts);
    }

    /** {@return whether the pass is over} */
    public boolean hasEnded() {
        return ends != null && !Instant.now().isBefore(ends);
    }

    /** {@return whether rewards can be unlocked now} */
    public boolean isRunning() {
        return !isUpcoming() && !hasEnded();
    }
}
