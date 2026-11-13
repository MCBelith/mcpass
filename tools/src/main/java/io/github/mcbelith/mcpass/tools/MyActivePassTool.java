package io.github.mcbelith.mcpass.tools;

import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

/**
 * Reads the calling player's active pass.
 */
public final class MyActivePassTool implements PluginTool {

    /**
     * The tool name.
     */
    public static final String NAME = "mcpass_get_my_active_pass";

    /**
     * The answer when the caller has no active pass.
     */
    static final String NONE = "You have no active pass. A pass is activated by right-clicking its pass head.";

    /**
     * The server access.
     */
    private final PassToolPort port;

    /**
     * Creates the tool.
     * @param port The server access.
     */
    public MyActivePassTool(PassToolPort port) {
        this.port = port;
    }

    @Override
    public String getName() {
        return NAME;
    }

    @Override
    public String getDescription() {
        return "Get the calling player's active MCPass pass, its points, its level and when it ends. Takes no arguments and "
            + "only ever reads the caller's own pass.";
    }

    @Override
    public String getParametersJsonSchema() {
        return PassTools.NO_ARGUMENTS;
    }

    @Override
    public List<String> getCategories() {
        return PassTools.CATEGORIES;
    }

    @Override
    public CompletableFuture<String> execute(Map<String, Object> arguments, ToolCaller caller) {
        return PassTools.forCaller(port, caller, account -> port.activePass(account)
            .thenApply(active -> active.map(pass -> "Your active pass:\n" + MyPassesTool.describe(pass)).orElse(NONE)));
    }
}
