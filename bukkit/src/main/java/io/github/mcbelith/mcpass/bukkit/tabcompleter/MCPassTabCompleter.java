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
 * <p>Completes the first-level subcommands, hiding the admin-only
 * {@code give} subcommand from senders without {@code mcpass.admin}, and offers
 * online player names for the target argument of {@code give}.</p>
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

    /** {@inheritDoc} */
    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String label, String[] args) {
        if (args.length == 1) {
            List<String> subs = new ArrayList<>(List.of("help", "gui", "list", "active", "activate"));
            if (sender.hasPermission(EDITOR_PERMISSION)) {
                subs.add("editor");
            }
            if (sender.hasPermission(ADMIN_PERMISSION)) {
                subs.add("give");
                subs.add("texture");
            }
            return filter(subs, args[0]);
        }

        // /mcpass gui [active|available|ended] — complete the tier name.
        if (args.length == 2 && (args[0].equalsIgnoreCase("gui") || args[0].equalsIgnoreCase("menu"))) {
            return filter(new ArrayList<>(List.of("active", "available", "ended")), args[1]);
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
