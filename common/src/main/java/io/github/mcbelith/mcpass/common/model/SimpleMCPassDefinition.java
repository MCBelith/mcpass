package io.github.mcbelith.mcpass.common.model;

import io.github.mcbelith.mcpass.api.model.MCPassDefinition;
import io.github.mcbelith.mcpass.api.model.PassCurrencies;

/**
 * The {@link MCPassDefinition} every storage backend answers with.
 *
 * @param getId The pass id.
 * @param getHeadTexture The Base64 head texture, blank for a plain head.
 * @param getCurrency The MCEconomy currency code, blank for none.
 * @param getLevelCost The price of one level, never below zero.
 * @param getMaxLevel The level cap, never below zero.
 * @param getName The display name, the id when blank.
 */
public record SimpleMCPassDefinition(String getId, String getHeadTexture, String getCurrency, long getLevelCost,
                                     int getMaxLevel, String getName) implements MCPassDefinition {

    /** Reads missing text as blank and negative numbers as 0. */
    public SimpleMCPassDefinition {
        getHeadTexture = getHeadTexture == null ? "" : getHeadTexture;
        getCurrency = PassCurrencies.normalize(getCurrency);
        getLevelCost = Math.max(0L, getLevelCost);
        getMaxLevel = Math.max(0, getMaxLevel);
        getName = getName == null || getName.isBlank() ? getId : getName;
    }
}
