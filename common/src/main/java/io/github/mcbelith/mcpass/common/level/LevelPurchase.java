package io.github.mcbelith.mcpass.common.level;

/**
 * The outcome of buying the next level of a pass.
 *
 * @param status What happened.
 * @param passId The pass the purchase was for, or null when there was none.
 * @param level The pass's level afterwards (the new level when bought).
 * @param maxLevel The pass's level cap.
 * @param currency The currency the level costs, or blank.
 * @param cost The price of one level.
 */
public record LevelPurchase(Status status, String passId, int level, int maxLevel, String currency, long cost) {

    /**
     * Why a purchase succeeded or stopped.
     */
    public enum Status {
        /** The level was bought and paid for. */
        BOUGHT,
        /** The next level can be bought; only {@code describe} answers this. */
        FOR_SALE,
        /** The account has no active pass. */
        NO_ACTIVE_PASS,
        /** The active pass has ended. */
        ENDED,
        /** The active pass sells no levels (no currency, price, or cap). */
        NOT_FOR_SALE,
        /** The pass names a reserved currency (a base coin or credit). */
        RESERVED_CURRENCY,
        /** The pass is already at its level cap. */
        MAX_LEVEL,
        /** No economy is installed or enabled. */
        ECONOMY_UNAVAILABLE,
        /** The economy does not know the pass's currency. */
        UNKNOWN_CURRENCY,
        /** The wallet was short; the level was given back. */
        PAYMENT_FAILED,
        /** Another purchase is running or changed the level first; nothing was charged. */
        CONFLICT,
        /** Storage or the economy did not work; a claimed level was given back. */
        FAILED
    }

    /**
     * Creates an outcome that names no pass.
     * @param status What happened.
     * @return The outcome.
     */
    static LevelPurchase of(Status status) {
        return new LevelPurchase(status, null, 0, 0, "", 0L);
    }
}
