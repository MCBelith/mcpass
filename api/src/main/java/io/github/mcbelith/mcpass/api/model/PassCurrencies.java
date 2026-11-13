package io.github.mcbelith.mcpass.api.model;

import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * The rules for the MCEconomy currency a pass sells its levels for.
 *
 * <p>MCEconomy's four base coins ({@code coin}, {@code copper}, {@code silver},
 * {@code gold}) are the server's own money and {@code credit} is its top-up
 * currency, so a pass never uses any of them: each pass takes a custom
 * currency, which several passes may share.</p>
 */
public final class PassCurrencies {

    /**
     * The currency codes a pass may never use: MCEconomy's base coins and credit.
     */
    public static final List<String> RESERVED = List.of("coin", "copper", "silver", "gold", "credit");

    /**
     * The longest currency code a backend stores.
     */
    public static final int MAX_LENGTH = 64;

    /**
     * The shape of a currency code: lower-case letters, digits, and underscores.
     */
    private static final Pattern CODE = Pattern.compile("[a-z0-9_]{1," + MAX_LENGTH + "}");

    /**
     * Prevents instantiation: this class holds constants and validators only.
     */
    private PassCurrencies() {
    }

    /**
     * Normalizes a currency code to the lower-case, trimmed form it is stored in.
     * @param code The code as typed; may be null.
     * @return The normalized code, or blank for null.
     */
    public static String normalize(String code) {
        return code == null ? "" : code.trim().toLowerCase(Locale.ROOT);
    }

    /**
     * Reports whether a currency code is one of {@link #RESERVED}.
     * @param code The code, in any case; may be null.
     * @return True when it names a base coin or credit.
     */
    public static boolean isReserved(String code) {
        return RESERVED.contains(normalize(code));
    }

    /**
     * Reports whether a currency code may be set on a pass: well formed and not reserved.
     * @param code The code, in any case; may be null.
     * @return True when a pass may sell levels for it.
     */
    public static boolean isAllowed(String code) {
        String normalized = normalize(code);
        return CODE.matcher(normalized).matches() && !RESERVED.contains(normalized);
    }
}
