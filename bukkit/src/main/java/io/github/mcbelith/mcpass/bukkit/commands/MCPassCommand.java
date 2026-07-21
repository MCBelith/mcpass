package io.github.mcbelith.mcpass.bukkit.commands;

import io.github.mcbelith.mcpass.bukkit.gui.PassEditorService;
import io.github.mcbelith.mcpass.bukkit.gui.PassGuiService;
import io.github.mcbelith.mcpass.bukkit.gui.PassGuiType;
import io.github.mcbelith.mcpass.bukkit.scheduler.Schedulers;
import io.github.mcbelith.mcpass.bukkit.util.PassHeadItem;
import io.github.mcbelith.mcpass.common.MCPassProvider;
import io.github.mcoriax.mcidentity.common.MCIdentityProvider;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;

import java.util.UUID;
import java.util.function.Consumer;

/**
 * Executor for the {@code /mcpass} command.
 *
 * <p>Subcommands:</p>
 * <ul>
 *   <li>{@code /mcpass help} — usage.</li>
 *   <li>{@code /mcpass list} — the passes owned by your active identity.</li>
 *   <li>{@code /mcpass active} — your active pass and its points.</li>
 *   <li>{@code /mcpass activate <passId>} — activate a pass for your active identity.</li>
 *   <li>{@code /mcpass give <passId> [player]} — give a pass activation head
 *       (Player Head). Requires {@code mcpass.admin}.</li>
 *   <li>{@code /mcpass editor [passId]} — open the pass editor. Requires
 *       {@code mcpass.editor}; naming a pass that does not exist also requires
 *       {@code mcpass.create}.</li>
 * </ul>
 *
 * <p>Every pass operation is keyed by the sender's <em>active identity</em>,
 * resolved through MCIdentity — never the base player UUID.</p>
 */
public class MCPassCommand implements CommandExecutor {

    /**
     * Permission node guarding administrative subcommands.
     */
    private static final String ADMIN_PERMISSION = "mcpass.admin";

    /**
     * Permission node guarding the in-game pass editor (OP by default).
     */
    private static final String EDITOR_PERMISSION = "mcpass.editor";

    /**
     * Permission node guarding creation of a brand-new pass id through the
     * editor (OP by default). Editing an existing pass needs only
     * {@link #EDITOR_PERMISSION}; defining a pass that does not exist yet also
     * needs this.
     */
    private static final String CREATE_PERMISSION = "mcpass.create";

    /**
     * The owning plugin.
     */
    private final Plugin plugin;

    /**
     * The service that builds and opens the pass menus.
     */
    private final PassGuiService guiService;

    /**
     * The service that builds and opens the pass editor menus.
     */
    private final PassEditorService editorService;

    /**
     * Creates the executor.
     * @param plugin The owning plugin.
     * @param guiService The pass menu service.
     * @param editorService The pass editor service.
     */
    public MCPassCommand(Plugin plugin, PassGuiService guiService, PassEditorService editorService) {
        this.plugin = plugin;
        this.guiService = guiService;
        this.editorService = editorService;
    }

    /** {@inheritDoc} */
    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (args.length == 0 || args[0].equalsIgnoreCase("help")) {
            sendHelp(sender);
            return true;
        }

        switch (args[0].toLowerCase()) {
            case "give" -> handleGive(sender, args);
            case "list" -> handleList(sender);
            case "active" -> handleActive(sender);
            case "activate" -> handleActivate(sender, args);
            case "gui", "menu" -> handleGui(sender, args);
            case "editor" -> handleEditor(sender, args);
            case "texture" -> handleTexture(sender, args);
            default -> sendHelp(sender);
        }
        return true;
    }

    /**
     * Opens the pass editor for the sender. With no pass id it opens the
     * selection menu; with a pass id it opens (creating if needed) that pass's
     * item editor. Requires the {@code mcpass.editor} permission (OP by default).
     * @param sender The command sender.
     * @param args The command arguments; {@code args[1]} optionally names a pass.
     */
    private void handleEditor(CommandSender sender, String[] args) {
        if (!sender.hasPermission(EDITOR_PERMISSION)) {
            sender.sendMessage("§cYou do not have permission to use the pass editor.");
            return;
        }
        if (!(sender instanceof Player player)) {
            sender.sendMessage("§cOnly players can open the pass editor.");
            return;
        }
        if (!MCPassProvider.hasDatabase()) {
            sender.sendMessage("§cThe pass system is still starting up. Try again shortly.");
            return;
        }
        if (args.length >= 2) {
            editorService.openOrCreate(player, args[1].toLowerCase(), sender.hasPermission(CREATE_PERMISSION));
        } else {
            editorService.openSelection(player);
        }
    }

    /**
     * Sets the head texture of a pass definition to a Base64 profile value.
     * Requires the {@code mcpass.admin} permission.
     * @param sender The command sender.
     * @param args The command arguments.
     */
    private void handleTexture(CommandSender sender, String[] args) {
        if (!sender.hasPermission(ADMIN_PERMISSION)) {
            sender.sendMessage("§cYou do not have permission to use that.");
            return;
        }
        if (!(sender instanceof Player player)) {
            sender.sendMessage("§cOnly players can use that.");
            return;
        }
        if (args.length < 3) {
            sender.sendMessage("§cUsage: /mcpass texture <passId> <base64>");
            return;
        }
        if (!MCPassProvider.hasDatabase()) {
            sender.sendMessage("§cThe pass system is still starting up. Try again shortly.");
            return;
        }
        editorService.setTexture(player, args[1].toLowerCase(), args[2]);
    }

    /**
     * Opens a pass menu tier for the sender.
     * @param sender The command sender.
     * @param args The command arguments; {@code args[1]} optionally selects the
     *             tier (active, available, or ended).
     */
    private void handleGui(CommandSender sender, String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage("§cOnly players can open the pass menu.");
            return;
        }
        PassGuiType type = PassGuiType.ACTIVE;
        if (args.length >= 2) {
            switch (args[1].toLowerCase()) {
                case "available" -> type = PassGuiType.AVAILABLE;
                case "ended" -> type = PassGuiType.ENDED;
                case "active" -> type = PassGuiType.ACTIVE;
                default -> {
                    player.sendMessage("§cUnknown menu: " + args[1] + " (active, available, ended)");
                    return;
                }
            }
        }
        guiService.open(player, type);
    }

    /**
     * Gives a pass activation head to the sender or a named target.
     * @param sender The command sender.
     * @param args The command arguments.
     */
    private void handleGive(CommandSender sender, String[] args) {
        if (!sender.hasPermission(ADMIN_PERMISSION)) {
            sender.sendMessage("§cYou do not have permission to use that.");
            return;
        }
        if (args.length < 2) {
            sender.sendMessage("§cUsage: /mcpass give <passId> [player]");
            return;
        }
        String passId = args[1].toLowerCase();
        Player target;
        if (args.length >= 3) {
            target = Bukkit.getPlayerExact(args[2]);
            if (target == null) {
                sender.sendMessage("§cPlayer not found: " + args[2]);
                return;
            }
        } else if (sender instanceof Player player) {
            target = player;
        } else {
            sender.sendMessage("§cConsole must name a target: /mcpass give <passId> <player>");
            return;
        }

        Schedulers.runForEntity(target, () -> {
            target.getInventory().addItem(PassHeadItem.create(plugin, passId, "§bPass: §f" + passId));
            target.sendMessage("§aYou received the activation head for pass §f" + passId + "§a.");
        });
        sender.sendMessage("§aGave the §f" + passId + "§a pass head to §f" + target.getName() + "§a.");
    }

    /**
     * Lists the passes owned by the sender's active identity.
     * @param sender The command sender.
     */
    private void handleList(CommandSender sender) {
        withActiveIdentity(sender, identityUuid ->
            MCPassProvider.instance.getPasses(identityUuid).thenAccept(passes -> {
                Player player = (Player) sender;
                if (passes.isEmpty()) {
                    message(player, "§7Your active identity owns no passes yet.");
                    return;
                }
                message(player, "§bPasses for your active identity:");
                passes.forEach(pass -> message(player, "§8- §f" + pass.getMcpassId()
                    + (pass.isActive() ? " §a(active)" : "") + " §7— " + pass.getPoints() + " pts"));
            }));
    }

    /**
     * Shows the sender's active pass and its points.
     * @param sender The command sender.
     */
    private void handleActive(CommandSender sender) {
        withActiveIdentity(sender, identityUuid ->
            MCPassProvider.instance.getActivePass(identityUuid).thenAccept(optActive -> {
                Player player = (Player) sender;
                if (optActive.isEmpty()) {
                    message(player, "§7You have no active pass. Activate one with a pass head or /mcpass activate.");
                    return;
                }
                message(player, "§bActive pass: §f" + optActive.get().getMcpassId()
                    + " §7— " + optActive.get().getPoints() + " pts");
            }));
    }

    /**
     * Activates a pass for the sender's active identity.
     * @param sender The command sender.
     * @param args The command arguments.
     */
    private void handleActivate(CommandSender sender, String[] args) {
        if (args.length < 2) {
            sender.sendMessage("§cUsage: /mcpass activate <passId>");
            return;
        }
        String passId = args[1].toLowerCase();
        withActiveIdentity(sender, identityUuid -> {
            Player player = (Player) sender;
            MCPassProvider.instance.setActivePass(identityUuid, passId)
                .thenRun(() -> message(player, "§aActivated pass §f" + passId + "§a."))
                .exceptionally(ex -> {
                    message(player, "§cCould not activate that pass.");
                    return null;
                });
        });
    }

    /**
     * Resolves the sender's active identity UUID and runs the given action with
     * it, reporting the common failure cases (not a player, systems not ready,
     * no active identity) to the sender.
     * @param sender The command sender.
     * @param action The action to run with the active identity UUID.
     */
    private void withActiveIdentity(CommandSender sender, Consumer<UUID> action) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage("§cOnly players can use that.");
            return;
        }
        if (!MCPassProvider.hasDatabase() || !MCIdentityProvider.hasDatabase()) {
            sender.sendMessage("§cThe pass system is still starting up. Try again shortly.");
            return;
        }
        MCIdentityProvider.instance.getActiveIdentity(player.getUniqueId()).thenAccept(optIdentity -> {
            if (optIdentity.isEmpty()) {
                message(player, "§cYou need an active identity first.");
                return;
            }
            action.accept(optIdentity.get());
        });
    }

    /**
     * Sends a message to a player on the thread that owns them.
     * @param player The recipient.
     * @param text The message.
     */
    private void message(Player player, String text) {
        Schedulers.runForEntity(player, () -> {
            if (player.isOnline()) {
                player.sendMessage(text);
            }
        });
    }

    /**
     * Prints the command usage.
     * @param sender The command sender.
     */
    private void sendHelp(CommandSender sender) {
        sender.sendMessage("§b/mcpass §7— MCPass commands:");
        sender.sendMessage("§8- §f/mcpass gui [active|available|ended] §7— open the pass menu");
        sender.sendMessage("§8- §f/mcpass list §7— list your active identity's passes");
        sender.sendMessage("§8- §f/mcpass active §7— show your active pass");
        sender.sendMessage("§8- §f/mcpass activate <passId> §7— activate a pass");
        if (sender.hasPermission(EDITOR_PERMISSION)) {
            sender.sendMessage("§8- §f/mcpass editor [passId] §7— open the pass item editor");
            if (sender.hasPermission(CREATE_PERMISSION)) {
                sender.sendMessage("§8  §7(naming a pass that does not exist creates it)");
            }
        }
        if (sender.hasPermission(ADMIN_PERMISSION)) {
            sender.sendMessage("§8- §f/mcpass give <passId> [player] §7— give a pass activation head");
            sender.sendMessage("§8- §f/mcpass texture <passId> <base64> §7— set a pass head texture");
        }
    }
}
