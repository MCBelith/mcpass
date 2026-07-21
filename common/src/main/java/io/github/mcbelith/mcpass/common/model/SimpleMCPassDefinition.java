package io.github.mcbelith.mcpass.common.model;

import io.github.mcbelith.mcpass.api.model.MCPassDefinition;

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
     * Creates a pass definition value.
     * @param id The pass id.
     * @param headTexture The Base64 head texture value, or blank for a plain head.
     */
    public SimpleMCPassDefinition(String id, String headTexture) {
        this.id = id;
        this.headTexture = headTexture == null ? "" : headTexture;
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
}
