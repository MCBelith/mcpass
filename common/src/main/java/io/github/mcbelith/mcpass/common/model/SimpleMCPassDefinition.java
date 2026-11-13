package io.github.mcbelith.mcpass.common.model;

import io.github.mcbelith.mcpass.api.model.MCPassDefinition;
import io.github.mcbelith.mcpass.api.model.PassCurrencies;

/**
 * Immutable {@link MCPassDefinition} value returned by every storage backend.
 *
 * <p>Backends read a {@code mcpass_id} row (or document, or JSON object) and hand
 * back one of these, so the mapping from storage to the API model lives in one
 * place instead of being repeated in each backend.</p>
 */
public final class SimpleMCPassDefinition implements MCPassDefinition {

    /**
     * The pass id (its name/code).
     */
    private final String id;

    /**
     * The Base64 head texture value; blank for a plain head.
     */
    private final String headTexture;

    /**
     * The MCEconomy currency levels are bought with; blank when none.
     */
    private final String currency;

    /**
     * The price of one level.
     */
    private final long levelCost;

    /**
     * The level cap.
     */
    private final int maxLevel;

    /**
     * Creates a pass definition value.
     * @param id The pass id.
     * @param headTexture The Base64 head texture value, or blank for a plain head.
     */
    public SimpleMCPassDefinition(String id, String headTexture) {
        this(id, headTexture, "", 0L, 0);
    }

    /**
     * Creates a pass definition value that may sell levels.
     * @param id The pass id.
     * @param headTexture The Base64 head texture value, or blank for a plain head.
     * @param currency The MCEconomy currency code, or blank for none.
     * @param levelCost The price of one level; negative values read as 0.
     * @param maxLevel The level cap; negative values read as 0.
     */
    public SimpleMCPassDefinition(String id, String headTexture, String currency, long levelCost, int maxLevel) {
        this.id = id;
        this.headTexture = headTexture == null ? "" : headTexture;
        this.currency = PassCurrencies.normalize(currency);
        this.levelCost = Math.max(0L, levelCost);
        this.maxLevel = Math.max(0, maxLevel);
    }

    /** {@inheritDoc} */
    @Override
    public String getId() {
        return id;
    }

    /** {@inheritDoc} */
    @Override
    public String getHeadTexture() {
        return headTexture;
    }

    /** {@inheritDoc} */
    @Override
    public String getCurrency() {
        return currency;
    }

    /** {@inheritDoc} */
    @Override
    public long getLevelCost() {
        return levelCost;
    }

    /** {@inheritDoc} */
    @Override
    public int getMaxLevel() {
        return maxLevel;
    }
}
