package io.github.mcbelith.mcpass.api.model;

/**
 * Represents a pass definition — the design of a pass rather than an identity's
 * ownership of one.
 *
 * <p>Where {@link MCPass} is a single owned pass keyed by an identity UUID, a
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
     * Gets the head texture shown for this pass, stored as the Base64
     * profile-property value. May be blank when no texture has been set, in
     * which case a plain Player Head is shown.
     * @return The Base64 head texture, never {@code null} but possibly blank.
     */
    String getHeadTexture();
}
