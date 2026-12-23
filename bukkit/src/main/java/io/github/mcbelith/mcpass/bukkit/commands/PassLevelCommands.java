package io.github.mcbelith.mcpass.bukkit.commands;

import io.github.mcbelith.mcpass.api.model.PassCurrencies;
import io.github.mcbelith.mcpass.bukkit.util.Replies;
import io.github.mcbelith.mcpass.common.MCPassProvider;
import io.github.mcbelith.mcpass.common.level.LevelPurchase;
import io.github.mcbelith.mcpass.common.level.PassEconomy;
import io.github.mcbelith.mcpass.common.level.PassLevelService;
import io.github.mcengine.mclibs.api.account.Account;
import org.bukkit.command.CommandSender;

import java.util.Locale;
import java.util.concurrent.CompletableFuture;

/**
 * The {@code /mcpass} subcommands about pass levels: showing and buying them,
 * and setting what they cost.
 */
public final class PassLevelCommands {

    private final MCPassProvider passes;
    private final PassLevelService levels;
    private final Replies replies;

    /**
     * Creates the subcommands.
     * @param passes The pass storage facade.
     * @param levels Prices and sells levels.
     * @param replies Sends answers from any thread.
     */
    public PassLevelCommands(MCPassProvider passes, PassLevelService levels, Replies replies) {
        this.passes = passes;
        this.levels = levels;
        this.replies = replies;
    }

    void level(CommandSender sender) {
        CommandGuards.asPlayer(sender, "§cOnly players can use that.", player ->
            replies.reportFailure(player, "§cCould not read your passes. Please try again.",
                levels.describe(Account.player(player.getUniqueId())).thenAccept(state -> show(player, state))));
    }

    void unlock(CommandSender sender) {
        CommandGuards.asPlayer(sender, "§cOnly players can use that.", player ->
            levels.buyNextLevel(Account.player(player.getUniqueId())).thenAccept(result ->
                replies.send(player, result.status() == LevelPurchase.Status.BOUGHT
                    ? "§aUnlocked level §f" + result.level() + "§a of pass §f" + result.passId()
                        + "§a for §f" + result.cost() + " " + result.currency() + "§a."
                    : "§c" + explain(result))));
    }

    void currency(CommandSender sender, String[] args) {
        if (!CommandGuards.allowed(sender, PassPermissions.ADMIN, "§cYou do not have permission to use that.")) {
            return;
        }
        if (args.length == 3 && args[2].equalsIgnoreCase("none")) {
            String passId = args[1].toLowerCase(Locale.ROOT);
            saveCurrency(sender, passId, "", 0L, 0, "§aPass §f" + passId + "§a no longer sells levels.");
        } else if (args.length < 5) {
            sender.sendMessage("§cUsage: /mcpass currency <passId> <currency> <costPerLevel> <maxLevel>");
            sender.sendMessage("§cor: /mcpass currency <passId> none");
        } else {
            sellLevels(sender, args[1].toLowerCase(Locale.ROOT), PassCurrencies.normalize(args[2]), args[3], args[4]);
        }
    }

    private void sellLevels(CommandSender sender, String passId, String currency, String costText, String capText) {
        long cost;
        int maxLevel;
        try {
            cost = Long.parseLong(costText);
            maxLevel = Integer.parseInt(capText);
        } catch (NumberFormatException e) {
            sender.sendMessage("§cThe cost and the level cap must be whole numbers.");
            return;
        }
        if (PassCurrencies.isReserved(currency)) {
            sender.sendMessage("§c" + currency + " is one of MCEconomy's base coins or credit (coin, copper, "
                + "silver, gold, credit). Give the pass a currency of its own.");
            return;
        }
        PassEconomy economy = levels.economy();
        if (economy.isAvailable() && !economy.hasCurrency(currency)) {
            sender.sendMessage("§cMCEconomy has no currency §f" + currency
                + "§c. Add it under currencies in MCEconomy's config.yml first.");
            return;
        }
        saveCurrency(sender, passId, currency, cost, maxLevel, "§aPass §f" + passId + "§a sells levels for §f"
            + cost + " " + currency + "§a each, up to level §f" + maxLevel + "§a.");
    }

    private void saveCurrency(CommandSender sender, String passId, String currency, long cost, int maxLevel,
                              String saved) {
        passes.getPassDefinition(passId).thenCompose(definition -> {
            if (definition.isEmpty()) {
                replies.send(sender, "§cThere is no pass named §f" + passId + "§c.");
                return CompletableFuture.completedFuture(null);
            }
            return passes.savePassCurrency(passId, currency, cost, maxLevel).thenRun(() -> {
                replies.send(sender, saved);
                if (!currency.isEmpty() && !levels.economy().isAvailable()) {
                    replies.send(sender, "§eMCEconomy is not running, so levels cannot be bought yet.");
                }
            });
        }).exceptionally(ex -> {
            Throwable cause = ex.getCause() != null ? ex.getCause() : ex;
            replies.send(sender, "§c" + (cause instanceof IllegalArgumentException ? cause.getMessage()
                : "Could not save the pass currency. See the server log."));
            return null;
        });
    }

    private void show(CommandSender player, LevelPurchase state) {
        if (state.status() == LevelPurchase.Status.NO_ACTIVE_PASS) {
            replies.send(player, "§7" + explain(state));
            return;
        }
        replies.send(player, "§bPass §f" + state.passId() + "§b — level §f" + state.level()
            + (state.maxLevel() > 0 ? "§7/" + state.maxLevel() : ""));
        replies.send(player, state.status() == LevelPurchase.Status.FOR_SALE
            ? "§7Next level: §f" + state.cost() + " " + state.currency() + " §7— buy it with §f/pass unlock"
            : "§7" + explain(state));
    }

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
            case FAILED -> "The level could not be bought. Please try again.";
            case BOUGHT, FOR_SALE -> "";
        };
    }
}
