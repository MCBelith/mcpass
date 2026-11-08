package io.github.mcbelith.mcpass.tools;

import io.github.mcbelith.mcpass.api.model.Account;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.function.Function;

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
     * The categories every tool belongs to.
     */
    static final List<String> CATEGORIES = List.of(CATEGORY_ID);

    /**
     * The answer to a caller that is not an online player.
     */
    static final String NOT_A_PLAYER = "Error: This tool is only available to an in-game player.";

    /**
     * The answer when pass storage cannot be read.
     */
    static final String READ_FAILED = "Error: Passes could not be read right now.";

    /**
     * The JSON schema of a tool that takes no arguments.
     */
    static final String NO_ARGUMENTS = "{\"type\":\"object\",\"properties\":{},\"additionalProperties\":false}";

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
    public static List<PluginTool> all(PassToolPort port) {
        return List.of(new MyPassesTool(port), new MyActivePassTool(port), new PassDefinitionsTool(port));
    }

    /**
     * Runs a read for the calling player's own account, refusing callers that
     * are not online players and reporting why a player has no account.
     * @param port The server access.
     * @param caller The caller.
     * @param read The read to run with the account.
     * @return A future that always completes with an answer.
     */
    static CompletableFuture<String> forCaller(PassToolPort port, ToolCaller caller,
                                               Function<Account, CompletableFuture<String>> read) {
        if (caller == null || caller.playerUuid().isEmpty()) {
            return CompletableFuture.completedFuture(NOT_A_PLAYER);
        }
        UUID uuid = caller.playerUuid().get();
        return port.isOnlinePlayer(uuid)
            .thenCompose(online -> {
                if (!Boolean.TRUE.equals(online)) {
                    return CompletableFuture.completedFuture(NOT_A_PLAYER);
                }
                return port.playerAccount(uuid).thenCompose(answer -> answer.account() == null
                    ? CompletableFuture.completedFuture("Error: " + answer.problem())
                    : read.apply(answer.account()));
            })
            .exceptionally(ex -> READ_FAILED);
    }
}
