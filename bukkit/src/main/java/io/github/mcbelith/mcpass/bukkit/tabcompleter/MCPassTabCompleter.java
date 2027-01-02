package io.github.mcbelith.mcpass.bukkit.tabcompleter;

import io.github.mcbelith.mcpass.bukkit.commands.PassPermissions;
import io.github.mcbelith.mcpass.bukkit.commands.PassSubcommands;
import io.github.mcbelith.mcpass.common.reward.TaskType;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;

/**
 * Tab completion for {@code /mcpass}.
 *
 * <p>Completes the subcommands the sender may use, and the passes, players, times and costs they take.</p>
 */
public class MCPassTabCompleter implements TabCompleter {

    /** The subcommands whose first argument is a pass. */
    private static final Set<String> NAMES_PASS = Set.of("get", "rewards", "info", "editor", "capture", "cost", "season",
        "delete", "give", "rename", "texture", "currency");

    private final BooleanSupplier economy;
    private final Supplier<List<String>> passIds;

    /**
     * Creates the completer.
     * @param economy Whether MCEconomy runs, asked at each completion.
     * @param passIds The ids of every pass, asked at each completion.
     */
    public MCPassTabCompleter(BooleanSupplier economy, Supplier<List<String>> passIds) {
        this.economy = economy;
        this.passIds = passIds;
    }

    /** {@inheritDoc} */
    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String label, String[] args) {
        if (args.length == 1) {
            List<String> subs = new ArrayList<>(List.of("help"));
            subs.addAll(PassSubcommands.allowed(sender));
            if (!economy.getAsBoolean()) {
                subs.remove("unlock");
            }
            return filter(subs, args[0]);
        }

        if (!PassSubcommands.isAllowed(sender, args[0].toLowerCase(Locale.ROOT))) {
            return List.of();
        }
        if (args.length == 2 && NAMES_PASS.contains(args[0].toLowerCase(Locale.ROOT))) {
            return filter(passIds.get(), args[1]);
        }
        if (args.length > 2) {
            List<String> more = switch (args[0].toLowerCase(Locale.ROOT)) {
                case "cost" -> cost(args);
                case "season" -> args.length == 3 ? List.of("now", "none") : args.length == 4 ? List.of("30d", "90d", "none")
                    : List.of();
                case "delete" -> args.length == 3 ? List.of("confirm") : List.of();
                default -> null;
            };
            if (more != null) {
                return filter(more, args[args.length - 1]);
            }
        }

        // /mcpass give <passId> [player] — complete online player names for the
        // third argument only.
        if (args.length == 3 && args[0].equalsIgnoreCase("give") && sender.hasPermission(PassPermissions.ADMIN)) {
            List<String> names = new ArrayList<>();
            for (Player online : sender.getServer().getOnlinePlayers()) {
                names.add(online.getName());
            }
            return filter(names, args[2]);
        }

        if (args.length == 2 && (args[0].equalsIgnoreCase("grant") && sender.hasPermission(PassPermissions.GRANT)
                || args[0].equalsIgnoreCase("points") && sender.hasPermission(PassPermissions.POINTS))) {
            return filter(sender.getServer().getOnlinePlayers().stream().map(Player::getName).toList(), args[1]);
        }

        // /mcpass currency <passId> <currency|none> <costPerLevel> <maxLevel>
        if (args[0].equalsIgnoreCase("currency") && sender.hasPermission(PassPermissions.ADMIN)) {
            return switch (args.length) {
                case 3 -> filter(List.of("none"), args[2]);
                case 4 -> args[2].equalsIgnoreCase("none") ? List.of() : filter(List.of("<costPerLevel>"), args[3]);
                case 5 -> filter(List.of("<maxLevel>"), args[4]);
                default -> List.of();
            };
        }

        return List.of();
    }

    /** cost <passId> <page> <numbers> <cost...> or cost <passId> default <cost...> */
    private static List<String> cost(String[] args) {
        if (args.length == 3) {
            return List.of("default", "1");
        }
        boolean ofPass = args[2].equalsIgnoreCase("default");
        if (args.length == 4 && !ofPass) {
            return List.of("all", "10-16", "18-26", "27-35", "36-44");
        }
        List<String> parts = new ArrayList<>(List.of("points:1000", "currency:", "item:", "free"));
        for (TaskType type : TaskType.values()) {
            parts.add(type.code() + ":");
        }
        if (args.length == 5 && !ofPass) {
            parts.add("default");
        }
        return parts;
    }

    /**
     * Filters candidates by a case-insensitive prefix.
     * @param candidates The candidate values.
     * @param prefix The typed prefix.
     * @return The matching candidates.
     */
    private static List<String> filter(List<String> candidates, String prefix) {
        String lower = prefix.toLowerCase(Locale.ROOT);
        List<String> matches = new ArrayList<>();
        for (String candidate : candidates) {
            if (candidate.toLowerCase(Locale.ROOT).startsWith(lower)) {
                matches.add(candidate);
            }
        }
        return matches;
    }
}
