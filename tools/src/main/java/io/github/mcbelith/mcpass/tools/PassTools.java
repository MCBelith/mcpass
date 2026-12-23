package io.github.mcbelith.mcpass.tools;

import io.github.mcengine.mclibs.api.account.Account;
import io.github.mcengine.mclibs.api.agent.AgentTool;
import io.github.mcengine.mclibs.api.agent.ToolCaller;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.function.Function;
import java.util.function.Supplier;

/**
 * The MCPass tool set and the helpers its tools share.
 */
public final class PassTools {

    /**
     * The MCAgents category the tools are filed under.
     */
    public static final String CATEGORY_ID = "mcpass";

    /**
     * What the category holds, written for the AI model.
     */
    public static final String CATEGORY_DESCRIPTION =
        "The server's passes (season, event and membership passes): read the caller's own passes and points, "
            + "and the passes the server offers.";

    /**
     * The answer to a caller that is not an online player.
     */
    static final String NOT_A_PLAYER = "Error: This tool is only available to an in-game player.";

    /**
     * The answer when pass storage cannot be read.
     */
    static final String READ_FAILED = "Error: Passes could not be read right now.";

    /**
     * Prevents instantiation: this class holds the tool set and helpers only.
     */
    private PassTools() {
    }

    /**
     * Builds every MCPass tool.
     * @param port The server access the tools read through.
     * @return The tools.
     */
    public static List<AgentTool> all(PassToolPort port) {
        return List.of(new MyPassesTool(port), new MyActivePassTool(port), new PassDefinitionsTool(port));
    }

    /**
     * Runs a read for the calling player's own account, refusing callers that
     * are not online players.
     * @param port The server access.
     * @param caller The caller.
     * @param read The read to run with the account.
     * @return A future that always completes with an answer.
     */
    static CompletableFuture<String> forCaller(PassToolPort port, ToolCaller caller,
                                               Function<Account, CompletableFuture<String>> read) {
        Optional<UUID> player = caller.playerUuid().filter(port::isOnlinePlayer);
        if (player.isEmpty()) {
            return CompletableFuture.completedFuture(NOT_A_PLAYER);
        }
        return answer(() -> read.apply(Account.player(player.get())));
    }

    /**
     * Runs a read, turning any failure into an error answer.
     * @param read The read.
     * @return A future that always completes with an answer.
     */
    static CompletableFuture<String> answer(Supplier<CompletableFuture<String>> read) {
        try {
            return read.get().exceptionally(ex -> READ_FAILED);
        } catch (RuntimeException e) {
            // Storage refuses new reads once MCPass is disabled.
            return CompletableFuture.completedFuture(READ_FAILED);
        }
    }
}
