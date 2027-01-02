package io.github.mcbelith.mcpass.bukkit.commands;

import org.bukkit.command.CommandSender;

/** The help of {@code /mcpass}: one line for each subcommand the reader may use. */
final class PassHelp {

    private PassHelp() {
    }

    /** Without MCEconomy no level can be bought, so {@code unlock} is not named. */
    static void send(CommandSender sender, boolean economy) {
        sender.sendMessage("§b/mcpass §7(or §b/pass§7) — MCPass commands:");
        line(sender, PassPermissions.GUI, "gui §7— open the pass menu");
        line(sender, PassPermissions.GET, "get <passId> §7— get the head of a pass you own");
        line(sender, PassPermissions.LIST, "list §7— list your passes");
        line(sender, PassPermissions.ACTIVE, "active §7— show your active pass");
        line(sender, PassPermissions.ALL, "all §7— list every pass of the server");
        line(sender, PassPermissions.REWARDS, "rewards [passId] §7— see and unlock the rewards of a pass");
        line(sender, PassPermissions.INFO, "info <passId> [page] §7— what a pass holds, costs and when it runs");
        line(sender, PassPermissions.LEVEL, "level §7— your active pass's level and next level price");
        if (economy) {
            line(sender, PassPermissions.UNLOCK, "unlock §7— buy the next level of your active pass");
        }
        line(sender, PassPermissions.CREATE,
            "create <passId> [headTexture] §7— create a pass (default head when omitted)");
        line(sender, PassPermissions.EDITOR, "editor [passId] §7— open the pass item editor");
        if (sender.hasPermission(PassPermissions.EDITOR) && sender.hasPermission(PassPermissions.CREATE)) {
            sender.sendMessage("§8  §7(naming a pass that does not exist creates it)");
        }
        line(sender, PassPermissions.CAPTURE,
            "capture <passId> [page] §7— copy your inventory (10-16, 18-44) to a new page or to this one");
        line(sender, PassPermissions.COST, "cost <passId> <page> <number|18-44|all> <cost|default> §7— price rewards");
        line(sender, PassPermissions.COST, "cost <passId> default <cost> §7— price every other reward of a pass");
        line(sender, PassPermissions.SEASON, "season <passId> <start|now|none> <end|30d|none> §7— when a pass runs");
        line(sender, PassPermissions.DELETE, "delete <passId> confirm §7— delete a pass for everybody");
        line(sender, PassPermissions.ADMIN, "give <passId> [player] [amount] §7— give pass keys, which can be traded");
        line(sender, PassPermissions.ADMIN, "texture <passId> <base64> §7— set a pass head texture");
        line(sender, PassPermissions.ADMIN,
            "currency <passId> <currency> <cost> <maxLevel> §7— sell levels for a currency");
        line(sender, PassPermissions.ADMIN, "currency <passId> none §7— stop selling levels");
        line(sender, PassPermissions.GRANT, "grant <player> <passId> §7— give a player a pass");
        line(sender, PassPermissions.POINTS, "points <player> <passId> <amount> §7— add points to a pass");
        line(sender, PassPermissions.RENAME, "rename <passId> <new name> §7— change the name of a pass");
        line(sender, PassPermissions.VERSION, "version check §7— check for a newer version");
    }

    private static void line(CommandSender sender, String node, String text) {
        if (sender.hasPermission(node)) {
            sender.sendMessage("§8- §f/mcpass " + text);
        }
    }
}
