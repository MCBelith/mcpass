package io.github.mcbelith.mcpass.api.model;

/**
 * Represents a pass definition — the design of a pass rather than an account's
 * ownership of one.
 *
 * <p>Where {@link MCPass} is a single owned pass keyed by an account, a
 * definition is global and keyed by the pass id (its name). It carries the head
 * texture shown for the pass in the menus (a Base64 profile-property value that
 * replaced the old {@code texture:} config section) and, through the
 * {@code mcpass_items} table, the item pages an operator lays out in the in-game
 * editor.</p>
 */
public interface MCPassDefinition {

    /**
     * Gets the pass id this definition describes (the pass name/code).
     * @return The pass id.
     */
    String getId();

    /**
     * The name players see. It can be changed; other rows refer to {@link #getId()}, which never changes.
     * @return The display name, the id when no other was given.
     */
    default String getName() {
        return getId();
    }

    /**
     * Gets the head texture shown for this pass, stored as the Base64
     * profile-property value. May be blank when no texture has been set, in
     * which case a plain Player Head is shown.
     * @return The Base64 head texture, never {@code null} but possibly blank.
     */
    String getHeadTexture();

    /**
     * Gets the MCEconomy currency this pass's levels are bought with. Passes may
     * share a currency or each use their own, but never one of
     * {@link PassCurrencies#RESERVED}.
     * @return The currency system code, or blank when the pass sells no levels.
     */
    default String getCurrency() {
        return "";
    }

    /**
     * Gets the price of one level, in {@link #getCurrency()}.
     * @return The price per level; {@code 0} when the pass sells no levels.
     */
    default long getLevelCost() {
        return 0L;
    }

    /**
     * Gets the highest level this pass can reach.
     * @return The level cap; {@code 0} when the pass sells no levels.
     */
    default int getMaxLevel() {
        return 0;
    }

    /**
     * Reports whether this pass sells levels: it names a currency that is not
     * reserved, a positive price, and a positive level cap.
     * @return True when a level can be bought.
     */
    default boolean sellsLevels() {
        String currency = getCurrency();
        return currency != null && !currency.isBlank() && !PassCurrencies.isReserved(currency)
            && getLevelCost() > 0 && getMaxLevel() > 0;
    }
}
