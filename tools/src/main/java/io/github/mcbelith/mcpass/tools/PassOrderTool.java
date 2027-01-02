package io.github.mcbelith.mcpass.tools;

import io.github.mcengine.mclibs.api.agent.AgentTool;
import io.github.mcengine.mclibs.api.agent.ToolCaller;
import io.github.mcengine.mclibs.common.text.ErrorText;

import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.function.BiFunction;

/** One tool that works on passes. A person confirms every call an AI makes, unless it only reads. */
record PassOrderTool(String name, String description, String schema, List<String> categories,
                     boolean needsConfirmation,
                     BiFunction<Map<String, Object>, ToolCaller, CompletableFuture<String>> work) implements AgentTool {

    /** A tool that changes something. */
    PassOrderTool(String name, String description, String schema, List<String> categories,
                  BiFunction<Map<String, Object>, ToolCaller, CompletableFuture<String>> work) {
        this(name, description, schema, categories, true, work);
    }

    @Override
    public String getName() {
        return this.name;
    }

    @Override
    public String getDescription() {
        return this.description;
    }

    @Override
    public String getParametersJsonSchema() {
        return this.schema;
    }

    @Override
    public List<String> getCategories() {
        return this.categories;
    }

    @Override
    public String getPermission() {
        return "mcpass.tool." + this.name;
    }

    @Override
    public CompletableFuture<String> execute(Map<String, Object> arguments, ToolCaller caller) {
        try {
            return this.work.apply(arguments, caller).exceptionally(error -> "Error: " + ErrorText.of(error));
        } catch (RuntimeException e) {
            return CompletableFuture.completedFuture("Error: " + ErrorText.of(e));
        }
    }
}
