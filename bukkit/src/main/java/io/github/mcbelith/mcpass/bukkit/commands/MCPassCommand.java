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
    private final PassRewardCommands rewards;

    /**
     * Creates the command.
     * @param plugin The MCPass plugin.
     * @param scheduler Reaches the thread that owns a player.
     * @param passes The MCPass API.
     * @param replies Sends answers from any thread.
     * @param menu The pass menu.
     * @param admin The administrative subcommands.
     * @param levels The pass level subcommands.
     * @param rewards The reward subcommands.
     */
    public MCPassCommand(Plugin plugin, PlatformScheduler scheduler, MCPassProvider passes, Replies replies,
                         PassGuiService menu, PassAdminCommands admin, PassLevelCommands levels,
                         PassRewardCommands rewards) {
        this.plugin = plugin;
        this.scheduler = scheduler;
        this.passes = passes;
        this.replies = replies;
        this.menu = menu;
        this.admin = admin;
        this.levels = levels;
        this.rewards = rewards;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        String subcommand = args.length == 0 ? "help" : args[0].toLowerCase(Locale.ROOT);
        // "menu" is another word for "gui".
        subcommand = subcommand.equals("menu") ? "gui" : subcommand;
        if (!PassSubcommands.isAllowed(sender, subcommand)) {
            sender.sendMessage("§cYou do not have permission to use that.");
            return true;
        }
        switch (subcommand) {
            case "give" -> admin.give(sender, args);
            case "get" -> get(sender, args);
            case "all" -> all(sender);
            case "grant" -> admin.grant(sender, args);
            case "points" -> admin.points(sender, args);
            case "rename" -> admin.rename(sender, args);
            case "list" -> list(sender);
            case "active" -> active(sender);
            case "create" -> admin.create(sender, args);
            case "gui" -> CommandGuards.asPlayer(sender, "§cOnly players can open the pass menu.", menu::open);
            case "editor" -> admin.editor(sender, args);
            case "texture" -> admin.texture(sender, args);
            case "rewards" -> rewards.rewards(sender, args);
            case "info" -> rewards.info(sender, args);
            case "capture" -> rewards.capture(sender, args);
            case "cost" -> rewards.cost(sender, args);
            case "season" -> rewards.season(sender, args);
            case "delete" -> rewards.delete(sender, args);
            case "level" -> levels.level(sender);
            case "unlock" -> levels.unlock(sender);
            case "currency" -> levels.currency(sender, args);
            default -> PassHelp.send(sender, passes.isEconomyAvailable());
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
                owned.forEach(pass -> replies.send(player, "§8- §f" + shown(pass.getMcpassId())
                    + (pass.isActive() ? " §a(active)" : "") + " §7— " + pass.getPoints() + " pts"));
            })));
    }

    private void active(CommandSender sender) {
        CommandGuards.asPlayer(sender, "§cOnly players can use that.", player ->
            replies.reportFailure(player, UNREADABLE, passes.getActivePass(account(player)).thenAccept(active ->
                replies.send(player, active
                    .map(pass -> "§bActive pass: §f" + shown(pass.getMcpassId()) + " §7— " + pass.getPoints() + " pts")
                    .orElse("§7You have no active pass. Activate one with its pass head.")))));
    }

    /** Every pass the server defines, for anyone who may see the list. */
    private void all(CommandSender sender) {
        replies.reportFailure(sender, "§cCould not read the passes. Please try again.",
            passes.getPassDefinitions().thenAccept(definitions -> {
                replies.send(sender, definitions.isEmpty() ? "§7This server has no passes yet." : "§bPasses:");
                definitions.forEach(definition -> replies.send(sender, "§8- §f" + definition.getId()
                    + (definition.getName().equals(definition.getId()) ? "" : " §7(" + definition.getName() + "§7)")
                    + (definition.sellsLevels() ? " §7— levels: " + definition.getLevelCost() + " "
                        + definition.getCurrency() + ", up to " + definition.getMaxLevel() : "")));
            }));
    }

    /** The name players see, and the id when it differs. */
    private String shown(String passId) {
        String title = menu.title(passId);
        return title.equalsIgnoreCase(passId) ? passId : title + " §7(" + passId + ")§f";
    }

    private static Account account(Player player) {
        return Account.player(player.getUniqueId());
    }
}
