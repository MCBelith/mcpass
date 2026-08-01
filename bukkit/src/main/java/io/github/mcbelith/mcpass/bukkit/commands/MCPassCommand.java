package io.github.mcbelith.mcpass.bukkit.commands;

import io.github.mcbelith.mcpass.bukkit.gui.PassEditorService;
import io.github.mcbelith.mcpass.bukkit.gui.PassGuiService;
import io.github.mcbelith.mcpass.bukkit.identity.ActiveIdentity;
import io.github.mcbelith.mcpass.bukkit.identity.MCIdentityBridge;
import io.github.mcbelith.mcpass.bukkit.scheduler.Schedulers;
import io.github.mcbelith.mcpass.bukkit.util.PassHeadItem;
import io.github.mcbelith.mcpass.common.MCPassProvider;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;

import java.util.Optional;
import java.util.UUID;
import java.util.function.Consumer;

/**
 * Executor for the {@code /mcpass} command.
 *
 * <p>Subcommands:</p>
 * <ul>
 *   <li>{@code /mcpass help} — usage.</li>
 *   <li>{@code /mcpass gui} — open the Available pass menu.</li>
 *   <li>{@code /mcpass list} — the passes owned by your active identity.</li>
 *   <li>{@code /mcpass active} — your active pass and its points.</li>
 *   <li>{@code /mcpass get <passId>} — get your own activation item for an
 *       existing pass, to right-click and activate it.</li>
 *   <li>{@code /mcpass create <passId> [headTexture]} — create a pass definition;
 *       the head texture is optional and defaults to a plain Player Head.
 *       Requires {@code mcpass.create}.</li>
 *   <li>{@code /mcpass give <passId> [player]} — give a pass activation head
 *       (Player Head). Requires {@code mcpass.admin}.</li>
 *   <li>{@code /mcpass editor [passId]} — open the pass editor. Requires
 *       {@code mcpass.editor}; naming a pass that does not exist also requires
 *       {@code mcpass.create}.</li>
 * </ul>
 *
 * <p>Every pass operation is keyed by the sender's <em>active identity</em>,
 * resolved through MCIdentity — never the base player UUID. A pass is activated
 * only by right-clicking its Player Head; there is no activate command.</p>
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
     * Resolves the sender's active identity through MCIdentity.
     */
    private final MCIdentityBridge identity;

    /**
     * Creates the executor.
     * @param plugin The owning plugin.
     * @param guiService The pass menu service.
     * @param editorService The pass editor service.
     * @param identity The MCIdentity bridge.
     */
    public MCPassCommand(Plugin plugin, PassGuiService guiService, PassEditorService editorService,
                         MCIdentityBridge identity) {
        this.plugin = plugin;
        this.guiService = guiService;
        this.editorService = editorService;
        this.identity = identity;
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
            case "get" -> handleGet(sender, args);
            case "list" -> handleList(sender);
            case "active" -> handleActive(sender);
            case "create" -> handleCreate(sender, args);
            case "gui", "menu" -> handleGui(sender);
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
     * Opens the Available pass menu for the sender. The Unavailable menu is
     * reached from the button inside it, so the command takes no tier argument.
     * @param sender The command sender.
     */
    private void handleGui(CommandSender sender) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage("§cOnly players can open the pass menu.");
            return;
        }
        guiService.open(player);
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
     * Gives the sender their own activation head for an existing pass, so a
     * player can obtain the item they right-click to activate a pass. Unlike
     * {@code give}, it always targets the sender and only works for a pass that
     * has been defined.
     * @param sender The command sender.
     * @param args The command arguments; {@code args[1]} is the pass id.
     */
    private void handleGet(CommandSender sender, String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage("§cOnly players can get a pass item.");
            return;
        }
        if (args.length < 2) {
            sender.sendMessage("§cUsage: /mcpass get <passId>");
            return;
        }
        if (!MCPassProvider.hasDatabase()) {
            sender.sendMessage("§cThe pass system is still starting up. Try again shortly.");
            return;
        }
        String passId = args[1].toLowerCase();
        MCPassProvider.instance.getPassDefinition(passId).thenAccept(existing -> {
            if (existing.isEmpty()) {
                message(player, "§cThere is no pass named §f" + passId + "§c.");
                return;
            }
            Schedulers.runForEntity(player, () -> {
                player.getInventory().addItem(PassHeadItem.create(plugin, passId, "§bPass: §f" + passId));
                player.sendMessage("§aYou received the activation head for pass §f" + passId + "§a.");
            });
        });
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
                    message(player, "§7You have no active pass. Activate one with its pass head.");
                    return;
                }
                message(player, "§bActive pass: §f" + optActive.get().getMcpassId()
                    + " §7— " + optActive.get().getPoints() + " pts");
            }));
    }

    /**
     * Creates a pass definition from a pass id and an optional Base64 head
     * texture. When no texture is given the pass uses the default — a plain
     * Player Head. Requires the {@code mcpass.create} permission.
     * @param sender The command sender.
     * @param args The command arguments.
     */
    private void handleCreate(CommandSender sender, String[] args) {
        if (!sender.hasPermission(CREATE_PERMISSION)) {
            sender.sendMessage("§cYou do not have permission to create a pass.");
            return;
        }
        if (args.length < 2) {
            sender.sendMessage("§cUsage: /mcpass create <passId> [headTexture]");
            return;
        }
        if (!MCPassProvider.hasDatabase()) {
            sender.sendMessage("§cThe pass system is still starting up. Try again shortly.");
            return;
        }
        String passId = args[1].toLowerCase();
        String headTexture = args.length >= 3 ? args[2] : "";
        editorService.createPass(sender, passId, headTexture);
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
        if (!MCPassProvider.hasDatabase() || !identity.isReady()) {
            sender.sendMessage("§cThe pass system is still starting up. Try again shortly.");
            return;
        }
        // MCIdentity's RAM session cache answers synchronously, so the identity
        // is resolved on the thread running the command.
        Optional<ActiveIdentity> optIdentity = identity.activeIdentity(player.getUniqueId());
        if (optIdentity.isEmpty()) {
            sender.sendMessage("§cYou need an active identity first.");
            return;
        }
        action.accept(optIdentity.get().identityUuid());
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
        sender.sendMessage("§8- §f/mcpass gui §7— open the pass menu");
        sender.sendMessage("§8- §f/mcpass get <passId> §7— get a pass's activation item");
        sender.sendMessage("§8- §f/mcpass list §7— list your active identity's passes");
        sender.sendMessage("§8- §f/mcpass active §7— show your active pass");
        if (sender.hasPermission(CREATE_PERMISSION)) {
            sender.sendMessage("§8- §f/mcpass create <passId> [headTexture] §7— create a pass (default head when omitted)");
        }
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
