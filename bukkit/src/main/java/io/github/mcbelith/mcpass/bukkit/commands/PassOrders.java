package io.github.mcbelith.mcpass.bukkit.commands;

import io.github.mcbelith.mcpass.bukkit.gui.PassHeadResolver;
import io.github.mcbelith.mcpass.common.MCPassProvider;
import io.github.mcbelith.mcpass.common.PassCodes;
import io.github.mcbelith.mcpass.common.PassEndedException;
import io.github.mcbelith.mcpass.common.level.LevelPurchase;
import io.github.mcbelith.mcpass.tools.PassOrderPort;
import io.github.mcengine.mclibs.api.account.Account;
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

    private final Plugin plugin;
    private final MCPassProvider passes;
    private final PassHeadResolver heads;

    /**
     * @param plugin The MCPass plugin.
     * @param passes The MCPass API.
     * @param heads The heads and names the menus show.
     */
    public PassOrders(Plugin plugin, MCPassProvider passes, PassHeadResolver heads) {
        this.plugin = plugin;
        this.passes = passes;
        this.heads = heads;
    }

    @Override
    public CompletableFuture<String> give(String player, String passId) {
        return toOwner(player, passId, (target, id) -> passes.hasPass(account(target), id).thenCompose(owned -> owned
            ? done("Error: " + target.getName() + " already has the pass " + id + ".")
            : passes.createPass(account(target), id)
                .thenApply(v -> "Gave " + target.getName() + " the pass " + id + ".")));
    }

    @Override
    public CompletableFuture<String> givePoints(String player, String passId, int amount) {
        if (amount < 1) {
            return done("Error: The amount must be a whole number above 0.");
        }
        return toOwner(player, passId, (target, id) -> passes.hasPass(account(target), id).thenCompose(owned -> !owned
            ? done("Error: " + target.getName() + " does not own the pass " + id + ".")
            : passes.addPoints(account(target), id, amount)
                .thenApply(v -> "Gave " + target.getName() + " " + amount + " points on the pass " + id + ".")));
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
