package io.github.mcbelith.mcpass.tools;

import io.github.mcbelith.mcpass.api.model.MCPassDefinition;
import io.github.mcengine.mclibs.api.agent.ToolCaller;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

/**
 * Lists the pass ids the server defines.
 */
public final class PassDefinitionsTool extends PassTool {

    /**
     * The tool name.
     */
    public static final String NAME = "mcpass_list_passes";

    /**
     * Creates the tool.
     * @param port The server access.
     */
    public PassDefinitionsTool(PassToolPort port) {
        super(port, NAME, "List the ids of every pass this server defines, and for each pass that sells levels, its "
            + "currency, price per level, and level cap. Takes no arguments and reads no player's data.");
    }

    @Override
    public CompletableFuture<String> execute(Map<String, Object> arguments, ToolCaller caller) {
        return PassTools.answer(() -> port.definitions().thenApply(PassDefinitionsTool::format));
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
        List<MCPassDefinition> sorted = definitions.stream()
            .sorted(java.util.Comparator.comparing(MCPassDefinition::getId)).toList();
        List<String> ids = sorted.stream().map(definition -> definition.getName().equals(definition.getId())
            ? definition.getId() : definition.getId() + " (shown as " + definition.getName() + ")").toList();
        StringBuilder answer = new StringBuilder("Passes on this server (" + ids.size() + "): " + String.join(", ", ids));
        for (MCPassDefinition definition : sorted) {
            if (definition.sellsLevels()) {
                answer.append("\n- ").append(definition.getId()).append(" sells levels for ")
                    .append(definition.getLevelCost()).append(' ').append(definition.getCurrency())
                    .append(" each, up to level ").append(definition.getMaxLevel())
                    .append(" (buy with /pass unlock while it is active)");
            }
        }
        return answer.toString();
    }
}
