package io.github.mcbelith.mcpass.bukkit.commands;

import io.github.mcbelith.mcpass.bukkit.gui.PassGuiService;
import io.github.mcbelith.mcpass.bukkit.util.PassHeadItem;
import io.github.mcbelith.mcpass.bukkit.util.Replies;
import io.github.mcbelith.mcpass.common.MCPassProvider;
import io.github.mcengine.mclibs.api.account.Account;
import io.github.mcengine.mclibs.bukkit.scheduler.PlatformScheduler;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;

import java.util.Locale;
import java.util.UUID;

/**
 * The {@code /mcpass} command: routes each subcommand, and answers the ones a
 * player reads their own passes with.
 *
 * <p>{@link PassAdminCommands} and {@link PassLevelCommands} hold the rest.</p>
 */
public final class MCPassCommand implements CommandExecutor {

    private static final String UNREADABLE = "§cCould not read your passes. Please try again.";

    private final Plugin plugin;
    private final PlatformScheduler scheduler;
    private final MCPassProvider passes;
    private final Replies replies;
    private final PassGuiService menu;
    private final PassAdminCommands admin;
    private final PassLevelCommands levels;

    /**
     * Creates the command.
     * @param plugin The MCPass plugin.
     * @param scheduler Reaches the thread that owns a player.
     * @param passes The MCPass API.
     * @param replies Sends answers from any thread.
     * @param menu The pass menu.
     * @param admin The administrative subcommands.
     * @param levels The pass level subcommands.
     */
    public MCPassCommand(Plugin plugin, PlatformScheduler scheduler, MCPassProvider passes, Replies replies,
                         PassGuiService menu, PassAdminCommands admin, PassLevelCommands levels) {
        this.plugin = plugin;
        this.scheduler = scheduler;
        this.passes = passes;
        this.replies = replies;
        this.menu = menu;
        this.admin = admin;
        this.levels = levels;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        switch (args.length == 0 ? "help" : args[0].toLowerCase(Locale.ROOT)) {
            case "give" -> admin.give(sender, args);
            case "get" -> get(sender, args);
            case "list" -> list(sender);
            case "active" -> active(sender);
            case "create" -> admin.create(sender, args);
            case "gui", "menu" -> CommandGuards.asPlayer(sender, "§cOnly players can open the pass menu.", menu::open);
            case "editor" -> admin.editor(sender, args);
            case "texture" -> admin.texture(sender, args);
            case "level" -> levels.level(sender);
            case "unlock" -> levels.unlock(sender);
            case "currency" -> levels.currency(sender, args);
            default -> help(sender);
        }
        return true;
    }

    private void get(CommandSender sender, String[] args) {
        CommandGuards.asPlayer(sender, "§cOnly players can get a pass item.", player -> {
            if (!CommandGuards.check(player, args.length >= 2, "§cUsage: /mcpass get <passId>")) {
                return;
            }
            String passId = args[1].toLowerCase(Locale.ROOT);
            boolean any = player.hasPermission(PassPermissions.GET_ANY);
            replies.reportFailure(player, "§cCould not read that pass. Please try again.",
                passes.getPassDefinition(passId).thenAcceptBoth(passes.hasPass(account(player), passId),
                    (definition, owned) -> {
                        if (definition.isEmpty()) {
                            replies.send(player, "§cThere is no pass named §f" + passId + "§c.");
                        } else if (!owned && !any) {
                            replies.send(player, "§cYou do not own the pass §f" + passId + "§c.");
                        } else {
                            scheduler.runForEntity(player,
                                () -> handOut(player, passId, any ? null : player.getUniqueId()));
                        }
                    }));
        });
    }

    /** Gives one head only, so that the command is no source of endless items. */
    private void handOut(Player player, String passId, UUID boundTo) {
        if (CommandGuards.check(player, !PassHeadItem.isHeldBy(plugin, player, passId),
                "§cYou already have the head of the pass §f" + passId + "§c.")
                && CommandGuards.check(player, player.getInventory().firstEmpty() >= 0, "§cYour inventory is full.")) {
            PassHeadItem.give(plugin, player, passId, boundTo);
        }
    }

    private void list(CommandSender sender) {
        CommandGuards.asPlayer(sender, "§cOnly players can use that.", player ->
            replies.reportFailure(player, UNREADABLE, passes.getPasses(account(player)).thenAccept(owned -> {
                if (owned.isEmpty()) {
                    replies.send(player, "§7You own no passes yet.");
                    return;
                }
                replies.send(player, "§bYour passes:");
                owned.forEach(pass -> replies.send(player, "§8- §f" + pass.getMcpassId()
                    + (pass.isActive() ? " §a(active)" : "") + " §7— " + pass.getPoints() + " pts"));
            })));
    }

    private void active(CommandSender sender) {
        CommandGuards.asPlayer(sender, "§cOnly players can use that.", player ->
            replies.reportFailure(player, UNREADABLE, passes.getActivePass(account(player)).thenAccept(active ->
                replies.send(player, active
                    .map(pass -> "§bActive pass: §f" + pass.getMcpassId() + " §7— " + pass.getPoints() + " pts")
                    .orElse("§7You have no active pass. Activate one with its pass head.")))));
    }

    private static Account account(Player player) {
        return Account.player(player.getUniqueId());
    }

    private static void help(CommandSender sender) {
        sender.sendMessage("§b/mcpass §7(or §b/pass§7) — MCPass commands:");
        sender.sendMessage("§8- §f/mcpass gui §7— open the pass menu");
        sender.sendMessage("§8- §f/mcpass get <passId> §7— get the head of a pass you own");
        sender.sendMessage("§8- §f/mcpass list §7— list your passes");
        sender.sendMessage("§8- §f/mcpass active §7— show your active pass");
        sender.sendMessage("§8- §f/mcpass level §7— your active pass's level and next level price");
        sender.sendMessage("§8- §f/mcpass unlock §7— buy the next level of your active pass");
        if (sender.hasPermission(PassPermissions.CREATE)) {
            sender.sendMessage("§8- §f/mcpass create <passId> [headTexture] §7— create a pass (default head when omitted)");
        }
        if (sender.hasPermission(PassPermissions.EDITOR)) {
            sender.sendMessage("§8- §f/mcpass editor [passId] §7— open the pass item editor");
            if (sender.hasPermission(PassPermissions.CREATE)) {
                sender.sendMessage("§8  §7(naming a pass that does not exist creates it)");
            }
        }
        if (sender.hasPermission(PassPermissions.ADMIN)) {
            sender.sendMessage("§8- §f/mcpass give <passId> [player] §7— give a pass activation head");
            sender.sendMessage("§8- §f/mcpass texture <passId> <base64> §7— set a pass head texture");
            sender.sendMessage("§8- §f/mcpass currency <passId> <currency> <cost> <maxLevel> §7— sell levels for a currency");
            sender.sendMessage("§8- §f/mcpass currency <passId> none §7— stop selling levels");
        }
        if (sender.hasPermission(PassPermissions.VERSION)) {
            sender.sendMessage("§8- §f/mcpass version check §7— check for a newer version");
        }
    }
}
