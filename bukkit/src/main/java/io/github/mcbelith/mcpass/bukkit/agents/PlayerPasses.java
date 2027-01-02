package io.github.mcbelith.mcpass.bukkit.agents;

import io.github.mcbelith.mcpass.api.model.MCPass;
import io.github.mcbelith.mcpass.common.MCPassProvider;
import io.github.mcbelith.mcpass.tools.MyPassesTool;
import io.github.mcengine.mclibs.api.account.Account;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Collectors;

/** Writes the passes of any player for an operator, one line each, with how many rewards they unlocked. */
public final class PlayerPasses {

    private final MCPassProvider passes;

    /**
     * @param passes The MCPass API.
     */
    public PlayerPasses(MCPassProvider passes) {
        this.passes = passes;
    }

    /**
     * @param player The player, online or not.
     * @return A future with the text.
     */
    public CompletableFuture<String> describe(UUID player) {
        Account account = Account.player(player);
        return passes.getPasses(account).thenCompose(owned -> {
            List<CompletableFuture<String>> lines = owned.stream().sorted(Comparator.comparing(MCPass::getMcpassId))
                .map(pass -> passes.getRewards(account, pass.getMcpassId()).thenApply(rewards ->
                    MyPassesTool.describe(pass) + ", rewards unlocked: " + rewards.unlocked().size())).toList();
            return CompletableFuture.allOf(lines.toArray(CompletableFuture[]::new)).thenApply(read -> lines.isEmpty()
                ? "Owns no passes." : lines.stream().map(CompletableFuture::join).collect(Collectors.joining("\n")));
        });
    }
}
