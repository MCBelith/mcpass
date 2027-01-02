package io.github.mcbelith.mcpass.bukkit.commands;

import io.github.mcbelith.mcpass.bukkit.gui.RewardMenu;
import io.github.mcbelith.mcpass.bukkit.util.Replies;
import io.github.mcbelith.mcpass.tools.PassRewardPort;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.Arrays;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/** The subcommands about the rewards of a pass. */
public final class PassRewardCommands {

    private final PassRewardPort orders;
    private final RewardMenu menu;
    private final Replies replies;

    /**
     * Creates the subcommands.
     * @param orders Reads and changes rewards.
     * @param menu The rewards as a menu.
     * @param replies Sends answers from any thread.
     */
    public PassRewardCommands(PassRewardPort orders, RewardMenu menu, Replies replies) {
        this.orders = orders;
        this.menu = menu;
        this.replies = replies;
    }

    void rewards(CommandSender sender, String[] args) {
        CommandGuards.asPlayer(sender, "§cOnly players can open the rewards.", player -> {
            if (args.length < 2) {
                menu.openActive(player);
            } else {
                menu.open(player, args[1].toLowerCase(Locale.ROOT), 1);
            }
        });
    }

    void info(CommandSender sender, String[] args) {
        if (CommandGuards.check(sender, args.length == 2 || args.length == 3 && isPage(args[2]),
                "§cUsage: /mcpass info <passId> [page]")) {
            answer(sender, orders.read(uuid(sender), args[1], args.length == 3 ? Integer.parseInt(args[2]) : 1));
        }
    }

    void capture(CommandSender sender, String[] args) {
        if (CommandGuards.check(sender, args.length == 2 || args.length == 3 && isPage(args[2]),
                "§cUsage: /mcpass capture <passId> [page]")) {
            answer(sender, orders.capture(uuid(sender), args[1], args.length == 3 ? Integer.parseInt(args[2]) : 0));
        }
    }

    void cost(CommandSender sender, String[] args) {
        if (args.length >= 4 && args[2].equalsIgnoreCase("default")) {
            answer(sender, orders.edit(args[1], Map.of("cost", rest(args, 3))));
        } else if (CommandGuards.check(sender, args.length >= 5 && isPage(args[2]),
                "§cUsage: /mcpass cost <passId> <page> <number|18-44|all> <cost|default> or /mcpass cost <passId> default <cost>")) {
            answer(sender, orders.editReward(uuid(sender), args[1], Integer.parseInt(args[2]), args[3], rest(args, 4), ""));
        }
    }

    void season(CommandSender sender, String[] args) {
        if (CommandGuards.check(sender, args.length == 4, "§cUsage: /mcpass season <passId> <start|now|none> <end|30d|none>")) {
            answer(sender, orders.edit(args[1], Map.of("starts", args[2], "ends", args[3])));
        }
    }

    void delete(CommandSender sender, String[] args) {
        if (CommandGuards.check(sender, args.length == 3 && args[2].equalsIgnoreCase("confirm"),
                "§cThis deletes a pass for everybody and cannot be undone: /mcpass delete <passId> confirm")) {
            answer(sender, orders.delete(args[1]));
        }
    }

    private void answer(CommandSender sender, CompletableFuture<String> answer) {
        replies.answer(sender, answer);
    }

    private static boolean isPage(String text) {
        return text.matches("[1-9][0-9]{0,5}");
    }

    private static String rest(String[] args, int from) {
        return String.join(" ", Arrays.copyOfRange(args, from, args.length));
    }

    private static UUID uuid(CommandSender sender) {
        return sender instanceof Player player ? player.getUniqueId() : null;
    }
}
