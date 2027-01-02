package io.github.mcbelith.mcpass.tools;

import io.github.mcbelith.mcpass.api.model.MCPass;
import io.github.mcengine.mclibs.api.agent.ToolCaller;

import java.time.Instant;
import java.util.Collection;
import java.util.Comparator;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

/**
 * Lists the calling player's own passes with their points and expiry.
 */
public final class MyPassesTool extends PassTool {

    /**
     * The tool name.
     */
    public static final String NAME = "mcpass_get_my_passes";

    /**
     * Creates the tool.
     * @param port The server access.
     */
    public MyPassesTool(PassToolPort port) {
        super(port, NAME, "List the calling player's own MCPass passes: each pass id, whether it is the active one, its points, "
            + "its level, and when it ends. Takes no arguments and only ever reads the caller's own passes.");
    }

    @Override
    public CompletableFuture<String> execute(Map<String, Object> arguments, ToolCaller caller) {
        return PassTools.forCaller(port, caller, account -> port.passes(account).thenApply(MyPassesTool::format));
    }

    /**
     * Formats the passes for the AI.
     * @param passes The caller's passes.
     * @return The answer text.
     */
    static String format(Collection<MCPass> passes) {
        if (passes.isEmpty()) {
            return "You own no passes yet.";
        }
        StringBuilder out = new StringBuilder("Your passes (" + passes.size() + "):");
        passes.stream().sorted(Comparator.comparing(MCPass::getMcpassId)).forEach(pass ->
            out.append('\n').append(describe(pass)));
        return out.toString();
    }

    /**
     * Describes one pass on one line.
     * @param pass The pass.
     * @return The line.
     */
    public static String describe(MCPass pass) {
        Instant end = pass.getTimeEnd();
        return "- " + pass.getMcpassId() + (pass.isActive() ? " (active)" : "") + ": " + pass.getPoints()
            + " points, level " + pass.getLevel() + ", " + (end == null ? "never ends" : "ends " + end);
    }
}
