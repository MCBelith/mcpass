package io.github.mcbelith.mcpass.bukkit.tabcompleter;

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
 * <p>Completes the first-level subcommands, hiding the permission-gated
 * {@code create}, {@code editor}, {@code give}, and {@code texture} subcommands
 * from senders without the matching permission, and offers online player names
 * for the target argument of {@code give}.</p>
 */
public class MCPassTabCompleter implements TabCompleter {

    /**
     * Permission node guarding administrative subcommands.
     */
    private static final String ADMIN_PERMISSION = "mcpass.admin";

    /**
     * Permission node guarding the in-game pass editor.
     */
    private static final String EDITOR_PERMISSION = "mcpass.editor";

    /**
     * Permission node guarding pass creation.
     */
    private static final String CREATE_PERMISSION = "mcpass.create";

    /** {@inheritDoc} */
    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String label, String[] args) {
        if (args.length == 1) {
            List<String> subs = new ArrayList<>(List.of("help", "gui", "get", "list", "active", "level", "unlock"));
            if (sender.hasPermission(CREATE_PERMISSION)) {
                subs.add("create");
            }
            if (sender.hasPermission(EDITOR_PERMISSION)) {
                subs.add("editor");
            }
            if (sender.hasPermission(ADMIN_PERMISSION)) {
                subs.add("give");
                subs.add("texture");
                subs.add("currency");
            }
            return filter(subs, args[0]);
        }

        // /mcpass give <passId> [player] — complete online player names for the
        // third argument only.
        if (args.length == 3 && args[0].equalsIgnoreCase("give") && sender.hasPermission(ADMIN_PERMISSION)) {
            List<String> names = new ArrayList<>();
            for (Player online : sender.getServer().getOnlinePlayers()) {
                names.add(online.getName());
            }
            return filter(names, args[2]);
        }

        // /mcpass currency <passId> <currency|none> <costPerLevel> <maxLevel>
        if (args[0].equalsIgnoreCase("currency") && sender.hasPermission(ADMIN_PERMISSION)) {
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
