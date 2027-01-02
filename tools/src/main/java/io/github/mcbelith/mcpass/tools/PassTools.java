package io.github.mcbelith.mcpass.tools;

import io.github.mcengine.mclibs.api.account.Account;
import io.github.mcengine.mclibs.api.agent.AgentTool;
import io.github.mcengine.mclibs.api.agent.ToolCaller;
import io.github.mcengine.mclibs.common.agent.ToolArguments;

import java.util.List;
import java.util.Map;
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
     * Builds the tools that change passes. Giving a pass or points can also be the reward of another plugin.
     * @param port Makes the changes.
     * @return The tools.
     */
    public static List<AgentTool> orders(PassOrderPort port) {
        List<String> own = List.of(CATEGORY_ID);
        List<String> reward = List.of(CATEGORY_ID, AgentTool.REWARD_CATEGORY);
        String pass = "\"pass\":{\"type\":\"string\",\"description\":\"The pass id\"}";
        String player = "\"player\":{\"type\":\"string\",\"description\":\"The name of an online player\"}";
        return List.of(
            new PassOrderTool("mcpass_give_pass", "Give an online player a pass the server defines.",
                schema(player + "," + pass, "\"player\",\"pass\""), reward,
                (arguments, caller) -> port.give(text(arguments, "player"), text(arguments, "pass"))),
            new PassOrderTool("mcpass_give_key",
                "Give an online player tradable key items of a pass. Whoever uses a key claims the pass.",
                schema(player + "," + pass + ",\"amount\":{\"type\":\"integer\",\"minimum\":1,\"maximum\":64}",
                    "\"player\",\"pass\""), reward,
                (arguments, caller) -> port.giveKey(text(arguments, "player"), text(arguments, "pass"),
                    ToolArguments.integer(arguments, "amount", 1, 1, 64))),
            new PassOrderTool("mcpass_give_points", "Add points to a pass an online player already owns.",
                schema(player + "," + pass + ",\"amount\":{\"type\":\"integer\",\"minimum\":1}",
                    "\"player\",\"pass\",\"amount\""), reward,
                (arguments, caller) -> port.givePoints(text(arguments, "player"), text(arguments, "pass"),
                    ToolArguments.integer(arguments, "amount", 0, 0, Integer.MAX_VALUE))),
            new PassOrderTool("mcpass_create_pass", "Create a new pass definition.",
                schema(pass + ",\"head_texture\":{\"type\":\"string\",\"description\":\"Base64 head texture, optional\"}",
                    "\"pass\""), own,
                (arguments, caller) -> port.create(text(arguments, "pass"), text(arguments, "head_texture"))),
            new PassOrderTool("mcpass_rename_pass", "Change the name players see for a pass. Its id stays.",
                schema(pass + ",\"name\":{\"type\":\"string\",\"maxLength\":64}", "\"pass\",\"name\""), own,
                (arguments, caller) -> port.rename(text(arguments, "pass"), text(arguments, "name"))),
            new PassOrderTool("mcpass_unlock_level",
                "Buy the next level of the calling player's own active pass. It costs the player money.",
                schema("", ""), own,
                (arguments, caller) -> forPlayer(caller, port::unlock)),
            new PassOrderTool("mcpass_activate_pass", "Make a pass the calling player owns their active one.",
                schema(pass, "\"pass\""), own,
                (arguments, caller) -> forPlayer(caller, uuid -> port.activate(uuid, text(arguments, "pass")))));
    }

    private static CompletableFuture<String> forPlayer(ToolCaller caller,
                                                       Function<UUID, CompletableFuture<String>> work) {
        return caller.playerUuid().map(work).orElseGet(() -> CompletableFuture.completedFuture(NOT_A_PLAYER));
    }

    private static String text(Map<String, Object> arguments, String name) {
        return ToolArguments.text(arguments, name);
    }

    private static String schema(String properties, String required) {
        return "{\"type\":\"object\",\"properties\":{" + properties + "},\"required\":[" + required
            + "],\"additionalProperties\":false}";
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
