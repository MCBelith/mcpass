package io.github.mcbelith.mcpass.tools;

import io.github.mcbelith.mcpass.api.model.MCPassDefinition;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

/**
 * Lists the pass ids the server defines.
 */
public final class PassDefinitionsTool implements PluginTool {

    /**
     * The tool name.
     */
    public static final String NAME = "mcpass_list_passes";

    /**
     * The server access.
     */
    private final PassToolPort port;

    /**
     * Creates the tool.
     * @param port The server access.
     */
    public PassDefinitionsTool(PassToolPort port) {
        this.port = port;
    }

    @Override
    public String getName() {
        return NAME;
    }

    @Override
    public String getDescription() {
        return "List the ids of every pass this server defines, so you can tell a player which passes exist. "
            + "Takes no arguments and reads no player's data.";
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
        CompletableFuture<Collection<MCPassDefinition>> definitions;
        try {
            definitions = port.definitions();
        } catch (RuntimeException e) {
            return CompletableFuture.completedFuture(PassTools.READ_FAILED);
        }
        return definitions.thenApply(PassDefinitionsTool::format).exceptionally(ex -> PassTools.READ_FAILED);
    }

    /**
     * Formats the definitions for the AI.
     * @param definitions The pass definitions.
     * @return The answer text.
     */
    static String format(Collection<MCPassDefinition> definitions) {
        if (definitions.isEmpty()) {
            return "This server defines no passes yet.";
        }
        List<String> ids = definitions.stream().map(MCPassDefinition::getId).sorted().toList();
        return "Passes on this server (" + ids.size() + "): " + String.join(", ", ids);
    }
}
