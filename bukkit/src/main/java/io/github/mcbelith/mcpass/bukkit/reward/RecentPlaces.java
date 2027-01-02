package io.github.mcbelith.mcpass.bukkit.reward;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

/** A set that forgets its oldest entries, so that it never grows past a limit. */
final class RecentPlaces {

    private RecentPlaces() {
    }

    /** {@return a set for one thread that keeps the newest {@code limit} entries} */
    static <T> Set<T> of(int limit) {
        return Collections.newSetFromMap(new LinkedHashMap<>() {
            @Override
            protected boolean removeEldestEntry(Map.Entry<T, Boolean> eldest) {
                return size() > limit;
            }
        });
    }
}
