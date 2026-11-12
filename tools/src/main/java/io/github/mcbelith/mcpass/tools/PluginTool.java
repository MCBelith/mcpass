package io.github.mcbelith.mcpass.tools;

import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

/**
 * A tool an AI can call, mirroring the MCAgents {@code AITool} contract.
 *
 * <p>MCPass does not compile against MCAgents. A {@code PluginTool} is
 * exposed to MCAgents through {@link MCAgentsToolAdapter}, which wraps it in a
 * proxy implementing {@code io.github.mcpaimon.mcagents.tools.AITool} and turns
 * the MCAgents account into a {@link ToolCaller}.</p>
 */
public interface PluginTool {

    /**
     * Gets the unique snake_case name the AI calls the tool by.
     * @return The tool name.
     */
    String getName();

    /**
     * Gets what the tool does, written for the AI model.
     * @return The tool description.
     */
    String getDescription();

    /**
     * Gets the JSON schema of the arguments the tool accepts.
     * @return A valid JSON schema string.
     */
    String getParametersJsonSchema();

    /**
     * Gets the MCAgents category ids the tool belongs to.
     * @return The category ids.
     */
    List<String> getCategories();

    /**
     * The prefix of the node a tool gets when it does not name one itself.
     */
    String PERMISSION_PREFIX = "mcpass.tool.";

    /**
     * Gets the permission node a player needs before MCAgents offers this tool
     * to the AI or runs it for them; operators always pass and the server
     * caller is never restricted. MCAgents 6.9.0 and later read it through
     * {@link MCAgentsToolAdapter}; older versions ignore it.
     *
     * @return the node; {@value #PERMISSION_PREFIX} followed by the tool name
     *         unless the tool overrides it.
     */
    default String getPermission() {
        return PERMISSION_PREFIX + getName();
    }

    /**
     * Runs the tool.
     * @param arguments The arguments the AI passed; never null.
     * @param caller The account the AI is acting for; never null.
     * @return A future holding the text sent back to the AI.
     */
    CompletableFuture<String> execute(Map<String, Object> arguments, ToolCaller caller);
}
