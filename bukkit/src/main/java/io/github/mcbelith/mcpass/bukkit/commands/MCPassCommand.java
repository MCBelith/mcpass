package io.github.mcbelith.mcpass.bukkit.commands;

import io.github.mcbelith.mcpass.api.model.Account;
import io.github.mcbelith.mcpass.api.model.PassCurrencies;
import io.github.mcbelith.mcpass.bukkit.gui.PassEditorService;
import io.github.mcbelith.mcpass.bukkit.gui.PassGuiService;
import io.github.mcbelith.mcpass.bukkit.scheduler.Schedulers;
import io.github.mcbelith.mcpass.bukkit.util.PassHeadItem;
import io.github.mcbelith.mcpass.common.MCPassProvider;
import io.github.mcbelith.mcpass.common.account.AccountLookup;
import io.github.mcbelith.mcpass.common.account.AccountResolver;
import io.github.mcbelith.mcpass.common.level.LevelPurchase;
import io.github.mcbelith.mcpass.common.level.PassEconomy;
import io.github.mcbelith.mcpass.common.level.PassLevelService;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;

import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;

/**
 * Executor for the {@code /mcpass} command.
 *
 * <p>Subcommands:</p>
 * <ul>
 *   <li>{@code /mcpass help} — usage.</li>
 *   <li>{@code /mcpass gui} — open the Available pass menu.</li>
 *   <li>{@code /mcpass list} — the passes you own.</li>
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
 *   <li>{@code /mcpass level} — the active pass's level and the next level's price.</li>
 *   <li>{@code /mcpass unlock} — buy the next level of the active pass with its
 *       MCEconomy currency.</li>
 *   <li>{@code /mcpass currency <passId> <currency> <costPerLevel> <maxLevel>} and
 *       {@code /mcpass currency <passId> none} — set or clear the currency a pass
 *       sells levels for; MCEconomy's base coins and credit are refused.
 *       Requires {@code mcpass.admin}.</li>
 * </ul>
 *
 * <p>The command is also reachable as {@code /pass}.</p>
 *
 * <p>Every pass operation is keyed by the sender's pass account: their
 * <em>active identity</em> when MCIdentity is bound, the player otherwise. A pass is activated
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
     * Turns the sender into the account that owns their passes.
     */
    private final AccountResolver accounts;

    /**
     * Sells pass levels for each pass's currency.
     */
    private final PassLevelService levels;

    /**
     * Creates the executor.
     * @param plugin The owning plugin.
     * @param guiService The pass menu service.
     * @param editorService The pass editor service.
     * @param accounts The account resolver.
     * @param levels The pass level seller.
     */
    public MCPassCommand(Plugin plugin, PassGuiService guiService, PassEditorService editorService,
                         AccountResolver accounts, PassLevelService levels) {
        this.levels = levels;
        this.plugin = plugin;
        this.guiService = guiService;
        this.editorService = editorService;
        this.accounts = accounts;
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
            case "level" -> handleLevel(sender);
            case "unlock" -> handleUnlock(sender);
            case "currency" -> handleCurrency(sender, args);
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
     * Lists the passes owned by the sender's pass account.
     * @param sender The command sender.
     */
    private void handleList(CommandSender sender) {
        withAccount(sender, account ->
            MCPassProvider.instance.getPasses(account).thenAccept(passes -> {
                Player player = (Player) sender;
                if (passes.isEmpty()) {
                    message(player, "§7You own no passes yet.");
                    return;
                }
                message(player, "§bYour passes:");
                passes.forEach(pass -> message(player, "§8- §f" + pass.getMcpassId()
                    + (pass.isActive() ? " §a(active)" : "") + " §7— " + pass.getPoints() + " pts"));
            }));
    }

    /**
     * Shows the sender's active pass and its points.
     * @param sender The command sender.
     */
    private void handleActive(CommandSender sender) {
        withAccount(sender, account ->
            MCPassProvider.instance.getActivePass(account).thenAccept(optActive -> {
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
     * Shows the active pass's level, its cap, and what the next level costs.
     * @param sender The command sender.
     */
    private void handleLevel(CommandSender sender) {
        withAccount(sender, account -> levels.describe(account).thenAccept(state -> {
            Player player = (Player) sender;
            if (state.status() == LevelPurchase.Status.NO_ACTIVE_PASS) {
                message(player, "§7You have no active pass. Activate one with its pass head.");
                return;
            }
            message(player, "§bPass §f" + state.passId() + "§b — level §f" + state.level()
                + (state.maxLevel() > 0 ? "§7/" + state.maxLevel() : ""));
            if (state.status() == LevelPurchase.Status.FOR_SALE) {
                message(player, "§7Next level: §f" + state.cost() + " " + state.currency()
                    + " §7— buy it with §f/pass unlock");
            } else {
                message(player, "§7" + explain(state));
            }
        }));
    }

    /**
     * Buys the next level of the sender's active pass.
     * @param sender The command sender.
     */
    private void handleUnlock(CommandSender sender) {
        withAccount(sender, account -> levels.buyNextLevel(account).thenAccept(result -> {
            Player player = (Player) sender;
            if (result.status() == LevelPurchase.Status.BOUGHT) {
                message(player, "§aUnlocked level §f" + result.level() + "§a of pass §f" + result.passId()
                    + "§a for §f" + result.cost() + " " + result.currency() + "§a.");
            } else {
                message(player, "§c" + explain(result));
            }
        }));
    }

    /**
     * Sets or clears the currency a pass sells levels for. Requires
     * {@code mcpass.admin}.
     * @param sender The command sender.
     * @param args The command arguments.
     */
    private void handleCurrency(CommandSender sender, String[] args) {
        if (!sender.hasPermission(ADMIN_PERMISSION)) {
            sender.sendMessage("§cYou do not have permission to use that.");
            return;
        }
        boolean clearing = args.length == 3 && args[2].equalsIgnoreCase("none");
        if (!clearing && args.length < 5) {
            sender.sendMessage("§cUsage: /mcpass currency <passId> <currency> <costPerLevel> <maxLevel>");
            sender.sendMessage("§cor: /mcpass currency <passId> none");
            return;
        }
        if (!MCPassProvider.hasDatabase()) {
            sender.sendMessage("§cThe pass system is still starting up. Try again shortly.");
            return;
        }
        String passId = args[1].toLowerCase();
        String currency = clearing ? "" : PassCurrencies.normalize(args[2]);
        long cost;
        int maxLevel;
        try {
            cost = clearing ? 0L : Long.parseLong(args[3]);
            maxLevel = clearing ? 0 : Integer.parseInt(args[4]);
        } catch (NumberFormatException e) {
            sender.sendMessage("§cThe cost and the level cap must be whole numbers.");
            return;
        }
        if (!clearing && PassCurrencies.isReserved(currency)) {
            sender.sendMessage("§c" + currency + " is one of MCEconomy's base coins or credit (coin, copper, "
                + "silver, gold, credit). Give the pass a currency of its own.");
            return;
        }
        PassEconomy economy = levels.economy();
        if (!clearing && economy.isAvailable() && !economy.hasCurrency(currency)) {
            sender.sendMessage("§cMCEconomy has no currency §f" + currency
                + "§c. Add it under currencies in MCEconomy's config.yml first.");
            return;
        }
        MCPassProvider.instance.getPassDefinition(passId).thenCompose(existing -> {
            if (existing.isEmpty()) {
                reply(sender, "§cThere is no pass named §f" + passId + "§c.");
                return CompletableFuture.completedFuture(null);
            }
            return MCPassProvider.instance.savePassCurrency(passId, currency, cost, maxLevel).thenRun(() -> {
                if (clearing) {
                    reply(sender, "§aPass §f" + passId + "§a no longer sells levels.");
                } else {
                    reply(sender, "§aPass §f" + passId + "§a sells levels for §f" + cost + " " + currency
                        + "§a each, up to level §f" + maxLevel + "§a.");
                    if (!economy.isAvailable()) {
                        reply(sender, "§eMCEconomy is not running, so levels cannot be bought yet.");
                    }
                }
            });
        }).exceptionally(ex -> {
            Throwable cause = ex.getCause() != null ? ex.getCause() : ex;
            reply(sender, "§c" + (cause instanceof IllegalArgumentException ? cause.getMessage()
                : "Could not save the pass currency. See the server log."));
            return null;
        });
    }

    /**
     * Turns a purchase outcome that bought nothing into a player-facing reason.
     * @param state The outcome.
     * @return The reason.
     */
    private static String explain(LevelPurchase state) {
        return switch (state.status()) {
            case NO_ACTIVE_PASS -> "You have no active pass. Activate one with its pass head.";
            case NOT_FOR_SALE -> "Pass " + state.passId() + " does not sell levels.";
            case RESERVED_CURRENCY -> "Pass " + state.passId() + " is set to a reserved currency; ask an admin to "
                + "give it a currency of its own.";
            case MAX_LEVEL -> "Pass " + state.passId() + " is already at its highest level.";
            case ECONOMY_UNAVAILABLE -> "Pass levels cannot be bought right now: MCEconomy is not running.";
            case UNKNOWN_CURRENCY -> "MCEconomy has no currency " + state.currency() + "; ask an admin.";
            case PAYMENT_FAILED -> "You need " + state.cost() + " " + state.currency() + " for the next level.";
            case CONFLICT -> "Your pass level just changed. Try again.";
            case BOUGHT, FOR_SALE -> "";
        };
    }

    /**
     * Resolves the sender's pass account and runs the given action with it,
     * reporting the common failure cases (not a player, systems not ready, no
     * active identity while MCIdentity is bound) to the sender.
     * @param sender The command sender.
     * @param action The action to run with the account.
     */
    private void withAccount(CommandSender sender, Consumer<Account> action) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage("§cOnly players can use that.");
            return;
        }
        if (!MCPassProvider.hasDatabase()) {
            sender.sendMessage("§cThe pass system is still starting up. Try again shortly.");
            return;
        }
        // Resolved synchronously (MCIdentity answers from its RAM session cache)
        // on the thread running the command.
        AccountLookup lookup = accounts.lookup(player.getUniqueId());
        if (lookup.account() == null) {
            sender.sendMessage("§c" + lookup.problem());
            return;
        }
        action.accept(lookup.account());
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
     * Sends a message from any thread: to a player on the thread that owns them,
     * to any other sender directly.
     * @param sender The recipient.
     * @param text The message.
     */
    private void reply(CommandSender sender, String text) {
        if (sender instanceof Player player) {
            message(player, text);
        } else {
            sender.sendMessage(text);
        }
    }

    /**
     * Prints the command usage.
     * @param sender The command sender.
     */
    private void sendHelp(CommandSender sender) {
        sender.sendMessage("§b/mcpass §7(or §b/pass§7) — MCPass commands:");
        sender.sendMessage("§8- §f/mcpass gui §7— open the pass menu");
        sender.sendMessage("§8- §f/mcpass get <passId> §7— get a pass's activation item");
        sender.sendMessage("§8- §f/mcpass list §7— list your passes");
        sender.sendMessage("§8- §f/mcpass active §7— show your active pass");
        sender.sendMessage("§8- §f/mcpass level §7— your active pass's level and next level price");
        sender.sendMessage("§8- §f/mcpass unlock §7— buy the next level of your active pass");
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
            sender.sendMessage("§8- §f/mcpass currency <passId> <currency> <cost> <maxLevel> §7— sell levels for a currency");
            sender.sendMessage("§8- §f/mcpass currency <passId> none §7— stop selling levels");
        }
    }
}
