package io.github.mcbelith.mcpass.bukkit.commands;

import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.function.Consumer;

/**
 * The checks a subcommand starts with. Each refuses with a message.
 */
final class CommandGuards {

    private CommandGuards() {
    }

    /**
     * Checks a permission.
     * @param sender The sender.
     * @param node The permission node.
     * @param refusal The message when the sender lacks it.
     * @return True when the sender may go on.
     */
    static boolean allowed(CommandSender sender, String node, String refusal) {
        return check(sender, sender.hasPermission(node), refusal);
    }

    /**
     * Checks a condition.
     * @param sender The sender.
     * @param met Whether it holds.
     * @param refusal The message when it does not.
     * @return True when the sender may go on.
     */
    static boolean check(CommandSender sender, boolean met, String refusal) {
        if (!met) {
            sender.sendMessage(refusal);
        }
        return met;
    }

    /**
     * Runs an action only a player can take.
     * @param sender The sender.
     * @param refusal The message when the sender is not a player.
     * @param action The action.
     */
    static void asPlayer(CommandSender sender, String refusal, Consumer<Player> action) {
        if (sender instanceof Player player) {
            action.accept(player);
        } else {
            sender.sendMessage(refusal);
        }
    }
}
