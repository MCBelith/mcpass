package io.github.mcbelith.mcpass.bukkit.commands;

/**
 * The permission nodes of the {@code /mcpass} subcommands. {@code plugin.yml}
 * declares each of them.
 */
public final class PassPermissions {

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
