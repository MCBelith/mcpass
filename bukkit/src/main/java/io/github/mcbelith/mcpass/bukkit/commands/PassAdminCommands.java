package io.github.mcbelith.mcpass.bukkit.commands;

import io.github.mcbelith.mcpass.bukkit.gui.PassDefinitionActions;
import io.github.mcbelith.mcpass.bukkit.gui.PassItemEditor;
import io.github.mcbelith.mcpass.bukkit.gui.PassSelectionMenu;
import io.github.mcbelith.mcpass.bukkit.util.PassHeadItem;
import io.github.mcbelith.mcpass.bukkit.util.Replies;
import io.github.mcbelith.mcpass.tools.PassOrderPort;
import io.github.mcengine.mclibs.bukkit.scheduler.PlatformScheduler;
import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;

import java.util.Arrays;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;

/**
 * The {@code /mcpass} subcommands that create, edit and hand out passes.
 */
public final class PassAdminCommands {

    private static final String DENIED = "§cYou do not have permission to use that.";

    private final Plugin plugin;
    private final PlatformScheduler scheduler;
    private final PassDefinitionActions definitions;
    private final PassItemEditor editor;
    private final PassSelectionMenu selection;
    private final PassOrderPort orders;
    private final Replies replies;

    /**
     * Creates the subcommands.
     * @param plugin The MCPass plugin.
     * @param scheduler Reaches the thread that owns a player.
     * @param definitions Creates passes and sets their heads.
     * @param editor The item editor.
     * @param selection The menu that picks a pass to edit.
     * @param orders Gives passes and points and renames passes.
     * @param replies Sends answers from any thread.
     */
    public PassAdminCommands(Plugin plugin, PlatformScheduler scheduler, PassDefinitionActions definitions,
                             PassItemEditor editor, PassSelectionMenu selection,
                             PassOrderPort orders, Replies replies) {
        this.plugin = plugin;
        this.scheduler = scheduler;
        this.definitions = definitions;
        this.editor = editor;
        this.selection = selection;
        this.orders = orders;
        this.replies = replies;
    }

    void create(CommandSender sender, String[] args) {
        if (CommandGuards.allowed(sender, PassPermissions.CREATE, "§cYou do not have permission to create a pass.")
                && CommandGuards.check(sender, args.length >= 2, "§cUsage: /mcpass create <passId> [headTexture]")) {
            definitions.create(sender, args[1].toLowerCase(Locale.ROOT), args.length >= 3 ? args[2] : "");
        }
    }

    void editor(CommandSender sender, String[] args) {
        if (!CommandGuards.allowed(sender, PassPermissions.EDITOR,
                "§cYou do not have permission to use the pass editor.")) {
            return;
        }
        CommandGuards.asPlayer(sender, "§cOnly players can open the pass editor.", player -> {
            if (args.length >= 2) {
                editor.openOrCreate(player, args[1].toLowerCase(Locale.ROOT), player.hasPermission(PassPermissions.CREATE));
            } else {
                selection.open(player);
            }
        });
    }

    void texture(CommandSender sender, String[] args) {
        if (!CommandGuards.allowed(sender, PassPermissions.ADMIN, DENIED)) {
            return;
        }
        CommandGuards.asPlayer(sender, "§cOnly players can use that.", player -> {
            if (CommandGuards.check(player, args.length >= 3, "§cUsage: /mcpass texture <passId> <base64>")) {
                definitions.setTexture(player, args[1].toLowerCase(Locale.ROOT), args[2]);
            }
        });
    }

    void grant(CommandSender sender, String[] args) {
        if (CommandGuards.check(sender, args.length >= 3, "§cUsage: /mcpass grant <player> <passId>")) {
            answer(sender, orders.give(args[1], args[2]));
        }
    }

    void points(CommandSender sender, String[] args) {
        if (!CommandGuards.check(sender, args.length >= 4 && args[3].matches("[0-9]{1,9}"),
                "§cUsage: /mcpass points <player> <passId> <amount>")) {
            return;
        }
        answer(sender, orders.givePoints(args[1], args[2], Integer.parseInt(args[3])));
    }

    void rename(CommandSender sender, String[] args) {
        if (CommandGuards.check(sender, args.length >= 3, "§cUsage: /mcpass rename <passId> <new name>")) {
            answer(sender, orders.rename(args[1], String.join(" ", Arrays.copyOfRange(args, 2, args.length))));
        }
    }

    private void answer(CommandSender sender, CompletableFuture<String> answer) {
        replies.reportFailure(sender, "§cThat did not work. Please try again.", answer.thenAccept(text ->
            replies.send(sender, (text.startsWith("Error: ") ? "§c" + text.substring(7) : "§a" + text))));
    }

    void give(CommandSender sender, String[] args) {
        if (!CommandGuards.allowed(sender, PassPermissions.ADMIN, DENIED)
                || !CommandGuards.check(sender, args.length >= 2, "§cUsage: /mcpass give <passId> [player]")) {
            return;
        }
        Player target = args.length >= 3 ? Bukkit.getPlayerExact(args[2])
            : sender instanceof Player player ? player : null;
        if (!CommandGuards.check(sender, target != null, args.length >= 3 ? "§cPlayer not found: " + args[2]
                : "§cConsole must name a target: /mcpass give <passId> <player>")) {
            return;
        }
        String passId = args[1].toLowerCase(Locale.ROOT);
        scheduler.runForEntity(target, () -> PassHeadItem.give(plugin, target, passId, null));
        sender.sendMessage("§aGave the §f" + passId + "§a pass head to §f" + target.getName() + "§a.");
    }
}
