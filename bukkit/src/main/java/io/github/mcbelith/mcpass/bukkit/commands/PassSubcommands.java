package io.github.mcbelith.mcpass.bukkit.commands;

import org.bukkit.command.CommandSender;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Which permission node each {@code /mcpass} subcommand needs. The command, its help and its tab completion all read
 * it, so a player is never told about a subcommand they may not use.
 */
public final class PassSubcommands {

    /** In the order the help and tab completion name them. */
    private static final Map<String, String> NODES = new LinkedHashMap<>();

    static {
        NODES.put("gui", PassPermissions.GUI);
        NODES.put("get", PassPermissions.GET);
        NODES.put("list", PassPermissions.LIST);
        NODES.put("active", PassPermissions.ACTIVE);
        NODES.put("all", PassPermissions.ALL);
        NODES.put("rewards", PassPermissions.REWARDS);
        NODES.put("info", PassPermissions.INFO);
        NODES.put("level", PassPermissions.LEVEL);
        NODES.put("unlock", PassPermissions.UNLOCK);
        NODES.put("create", PassPermissions.CREATE);
        NODES.put("editor", PassPermissions.EDITOR);
        NODES.put("capture", PassPermissions.CAPTURE);
        NODES.put("cost", PassPermissions.COST);
        NODES.put("season", PassPermissions.SEASON);
        NODES.put("delete", PassPermissions.DELETE);
        NODES.put("give", PassPermissions.ADMIN);
        NODES.put("grant", PassPermissions.GRANT);
        NODES.put("points", PassPermissions.POINTS);
        NODES.put("rename", PassPermissions.RENAME);
        NODES.put("texture", PassPermissions.ADMIN);
        NODES.put("currency", PassPermissions.ADMIN);
    }

    private PassSubcommands() {
    }

    /**
     * @param sender     Who asks.
     * @param subcommand A subcommand in lower case.
     * @return whether the sender may use it. Everyone may use one that does not exist, because that shows the help.
     */
    public static boolean isAllowed(CommandSender sender, String subcommand) {
        String node = NODES.get(subcommand);
        return node == null || sender.hasPermission(node);
    }

    /**
     * @param sender Who asks.
     * @return the subcommands the sender may use.
     */
    public static List<String> allowed(CommandSender sender) {
        return NODES.keySet().stream().filter(subcommand -> isAllowed(sender, subcommand)).toList();
    }
}
