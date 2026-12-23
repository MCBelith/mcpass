package io.github.mcbelith.mcpass.bukkit.tabcompleter;

import io.github.mcbelith.mcpass.bukkit.commands.PassPermissions;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Tab completion for {@code /mcpass}.
 *
 * <p>Completes the first-level subcommands, hiding the ones the sender has
 * no permission for, and offers online player names for the target argument of
 * {@code give}.</p>
 */
public class MCPassTabCompleter implements TabCompleter {

    /** {@inheritDoc} */
    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String label, String[] args) {
        if (args.length == 1) {
            List<String> subs = new ArrayList<>(List.of("help", "gui", "get", "list", "active", "level", "unlock"));
            if (sender.hasPermission(PassPermissions.CREATE)) {
                subs.add("create");
            }
            if (sender.hasPermission(PassPermissions.EDITOR)) {
                subs.add("editor");
            }
            if (sender.hasPermission(PassPermissions.ADMIN)) {
                subs.add("give");
                subs.add("texture");
                subs.add("currency");
            }
            return filter(subs, args[0]);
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
