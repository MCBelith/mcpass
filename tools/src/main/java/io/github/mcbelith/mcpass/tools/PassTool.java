package io.github.mcbelith.mcpass.tools;

import io.github.mcengine.mclibs.api.agent.AgentTool;

import java.util.List;

/**
 * What every MCPass tool has in common: it takes no arguments, sits in the
 * MCPass category, and is guarded by {@code mcpass.tool.} plus its name.
 */
abstract class PassTool implements AgentTool {

    private static final String PERMISSION_PREFIX = "mcpass.tool.";
    private static final String NO_ARGUMENTS = "{\"type\":\"object\",\"properties\":{},\"additionalProperties\":false}";

    /** The server access. */
    protected final PassToolPort port;

    private final String name;
    private final String description;

    /**
     * Creates the tool.
     * @param port The server access.
     * @param name The unique tool name.
     * @param description What the tool does, written for the AI model.
     */
    PassTool(PassToolPort port, String name, String description) {
        this.port = port;
        this.name = name;
        this.description = description;
    }

    @Override
    public final String getName() {
        return name;
    }

    @Override
    public final String getDescription() {
        return description;
    }

    @Override
    public final String getParametersJsonSchema() {
        return NO_ARGUMENTS;
    }

    @Override
    public final List<String> getCategories() {
        return List.of(PassTools.CATEGORY_ID);
    }

    @Override
    public final String getPermission() {
        return PERMISSION_PREFIX + name;
    }
}
