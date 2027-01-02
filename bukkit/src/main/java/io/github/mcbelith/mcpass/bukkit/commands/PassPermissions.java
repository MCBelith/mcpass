package io.github.mcbelith.mcpass.bukkit.commands;

/**
 * The permission nodes of the {@code /mcpass} subcommands. {@code plugin.yml}
 * declares each of them.
 */
public final class PassPermissions {

    /** Listing every pass the server defines. */
    public static final String ALL = "mcpass.all";

    /** Giving a player a pass with {@code /mcpass grant}. */
    public static final String GRANT = "mcpass.grant";

    /** Adding points to a player's pass with {@code /mcpass points}. */
    public static final String POINTS = "mcpass.points";

    /** Changing the name of a pass with {@code /mcpass rename}. */
    public static final String RENAME = "mcpass.rename";

    /** Opening the pass menu. */
    public static final String GUI = "mcpass.gui";

    /** Getting the head of a pass the player owns. */
    public static final String GET = "mcpass.get";

    /** Listing the own passes. */
    public static final String LIST = "mcpass.list";

    /** Showing the own active pass. */
    public static final String ACTIVE = "mcpass.active";

    /** Showing the level of the own active pass and the price of the next one. */
    public static final String LEVEL = "mcpass.level";

    /** Buying the next level of the own active pass. */
    public static final String UNLOCK = "mcpass.unlock";

    /** Administrative subcommands: give, texture and currency. */
    public static final String ADMIN = "mcpass.admin";

    /** Getting the head of a pass the player does not own, with {@code /mcpass get}. */
    public static final String GET_ANY = "mcpass.get.any";

    /** The in-game pass editor. */
    public static final String EDITOR = "mcpass.editor";

    /** Creating a pass. */
    public static final String CREATE = "mcpass.create";

    /**
     * Checking for a newer version with {@code /mcpass version check}.
     */
    public static final String VERSION = "mcpass.version";

    private PassPermissions() {
    }
}
