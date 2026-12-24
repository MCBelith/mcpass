package io.github.mcbelith.mcpass.common;

import java.util.Locale;

/**
 * The form pass ids are stored in, so that {@code VIP} and {@code vip} are one pass.
 */
public final class PassCodes {

    private PassCodes() {
    }

    /**
     * Lower-cases a pass id the same way in every language.
     * @param id The pass id, or null.
     * @return The lower-cased id, or null.
     */
    public static String lower(String id) {
        return id != null ? id.toLowerCase(Locale.ROOT) : null;
    }
}
