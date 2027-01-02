package io.github.mcbelith.mcpass.bukkit.commands;

import io.github.mcbelith.mcpass.bukkit.gui.PassHeadResolver;
import io.github.mcbelith.mcpass.bukkit.util.PassHeadItem;
import io.github.mcbelith.mcpass.common.MCPassProvider;
import io.github.mcbelith.mcpass.common.PassCodes;
import io.github.mcbelith.mcpass.common.PassEndedException;
import io.github.mcbelith.mcpass.common.level.LevelPurchase;
import io.github.mcbelith.mcpass.tools.PassOrderPort;
import io.github.mcengine.mclibs.api.account.Account;
import io.github.mcengine.mclibs.bukkit.message.PlayerAlerts;
import io.github.mcengine.mclibs.bukkit.scheduler.PlatformScheduler;
import io.github.mcengine.mclibs.common.log.LogDraft;
import io.github.mcengine.mclibs.common.log.PluginLog;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;

import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.function.BiFunction;
import java.util.function.Function;

/**
 * The changes to passes that the commands and the AI tools share. It checks who and what is asked for, so that no
 * caller can give a pass nobody defined or take one by activating it.
 */
public final class PassOrders implements PassOrderPort {

    private static final int MAX_NAME = 64;
    private static final int MAX_ID = 255;
    private static final int MAX_KEYS = 64;

    private final Plugin plugin;
    private final MCPassProvider passes;
    private final PassHeadResolver heads;
    private final PlatformScheduler scheduler;
    private final PluginLog log;
    private final PlayerAlerts alerts;

    /**
     * @param plugin The MCPass plugin.
     * @param passes The MCPass API.
     * @param heads The heads and names the menus show.
     * @param scheduler Hands out items on the player's thread.
     * @param log Where given keys are written.
     * @param alerts Tells players what they were given.
     */
    public PassOrders(Plugin plugin, MCPassProvider passes, PassHeadResolver heads, PlatformScheduler scheduler,
                      PluginLog log, PlayerAlerts alerts) {
        this.plugin = plugin;
        this.passes = passes;
        this.heads = heads;
        this.scheduler = scheduler;
        this.log = log;
        this.alerts = alerts;
    }

    @Override
    public CompletableFuture<String> give(String player, String passId) {
        return toOwner(player, passId, (target, id) -> passes.hasPass(account(target), id).thenCompose(owned -> owned
            ? done("Error: " + target.getName() + " already has the pass " + id + ".")
            : passes.createPass(account(target), id)
                .thenApply(v -> {
                    alerts.good(target.getUniqueId(), "pass_received", "You got the pass " + id + '.');
                    return "Gave " + target.getName() + " the pass " + id + ".";
                })));
    }

    @Override
    public CompletableFuture<String> giveKey(String player, String passId, int amount) {
        if (amount < 1 || amount > MAX_KEYS) {
            return done("Error: The amount of keys is a whole number from 1 to " + MAX_KEYS + ".");
        }
        return toOwner(player, passId, (target, id) -> {
            scheduler.runForEntity(target, () -> PassHeadItem.giveKeys(plugin, target, id, amount));
            log.record(LogDraft.audit("pass.key_given").player(target.getUniqueId()).with("pass", id)
                .with("amount", amount));
            alerts.good(target.getUniqueId(), "pass_received", "You got " + amount + " key(s) of the pass " + id
                + ". Right click a key to use it.");
            return done("Gave " + target.getName() + " " + amount + " key(s) of the pass " + id + ".");
        });
    }

    @Override
    public CompletableFuture<String> givePoints(String player, String passId, int amount) {
        if (amount < 1) {
            return done("Error: The amount must be a whole number above 0.");
        }
        return toOwner(player, passId, (target, id) -> passes.hasPass(account(target), id).thenCompose(owned -> !owned
            ? done("Error: " + target.getName() + " does not own the pass " + id + ".")
            : passes.addPoints(account(target), id, amount)
                .thenApply(v -> {
                    alerts.good(target.getUniqueId(), "points_received", "You got " + amount + " points on the pass "
                        + id + '.');
                    return "Gave " + target.getName() + " " + amount + " points on the pass " + id + ".";
                })));
    }

    @Override
    public CompletableFuture<String> create(String passId, String headTexture) {
        String id = PassCodes.lower(passId.trim());
        if (id.isEmpty() || id.length() > MAX_ID || id.contains(" ") || id.equals("active")) {
            return done("Error: A pass id is one word, and not 'active'.");
        }
        return passes.getPassDefinition(id).thenCompose(existing -> existing.isPresent()
            ? done("Error: The pass " + id + " already exists.")
            : passes.savePassDefinition(id, headTexture).thenApply(v -> {
                heads.put(id, headTexture);
                return "Created the pass " + id + ".";
            }));
    }

    @Override
    public CompletableFuture<String> rename(String passId, String name) {
        String shown = name.trim();
        if (shown.isEmpty() || shown.length() > MAX_NAME) {
            return done("Error: A name has 1 to " + MAX_NAME + " characters.");
        }
        return defined(passId, id -> passes.renamePass(id, shown).thenApply(v -> {
            heads.rename(id, shown);
            return "The pass " + id + " is now shown as " + shown + ".";
        }));
    }

    @Override
    public CompletableFuture<String> unlock(UUID playerUuid) {
        return passes.buyNextLevel(Account.player(playerUuid)).thenApply(result ->
            result.status() == LevelPurchase.Status.BOUGHT
                ? "Unlocked level " + result.level() + " of pass " + result.passId() + " for " + result.cost() + " "
                    + result.currency() + "."
                : "Error: " + PassLevelCommands.explain(result));
    }

    @Override
    public CompletableFuture<String> activate(UUID playerUuid, String passId) {
        Account account = Account.player(playerUuid);
        String id = PassCodes.lower(passId.trim());
        // Activating gives the pass to an account without it, so ownership is checked first.
        return passes.hasPass(account, id).thenCompose(owned -> !owned
            ? done("Error: You do not own the pass " + id + ".")
            : passes.setActivePass(account, id).thenApply(v -> "Activated pass " + id + ".")
                .exceptionallyCompose(error -> error.getCause() instanceof PassEndedException
                    ? done("Error: That pass has ended.") : CompletableFuture.failedFuture(error)));
    }

    private CompletableFuture<String> defined(String passId, Function<String, CompletableFuture<String>> work) {
        String id = PassCodes.lower(passId.trim());
        return passes.getPassDefinition(id).thenCompose(definition -> definition.isEmpty()
            ? done("Error: There is no pass " + id + ".") : work.apply(id));
    }

    private CompletableFuture<String> toOwner(String name, String passId,
                                              BiFunction<Player, String, CompletableFuture<String>> work) {
        Player target = plugin.getServer().getPlayerExact(name.trim());
        if (target == null) {
            return done("Error: Player " + name + " is not online.");
        }
        return defined(passId, id -> work.apply(target, id));
    }

    private static Account account(Player player) {
        return Account.player(player.getUniqueId());
    }

    private static CompletableFuture<String> done(String answer) {
        return CompletableFuture.completedFuture(answer);
    }
}
