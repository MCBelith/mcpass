package io.github.mcbelith.mcpass.bukkit.agents;

import io.github.mcbelith.mcpass.tools.MCAgentsToolAdapter;
import io.github.mcbelith.mcpass.tools.PassTools;
import io.github.mcbelith.mcpass.tools.PluginTool;
import org.bukkit.plugin.Plugin;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.logging.Logger;

/**
 * Registers MCPass's AI tools with MCAgents, which is an optional soft
 * dependency.
 *
 * <p>MCPass does not compile against MCAgents. The bridge reads the running
 * MCAgents plugin's provider through {@code getProvider()}, loads the
 * {@code AITool} interface from MCAgents' class loader, and hands it one proxy
 * per tool through {@code registerTool}. MCAgents has no way to unregister a
 * tool, so after MCPass alone is reloaded the old tools answer with an error
 * until MCAgents restarts.</p>
 */
public final class MCAgentsBridge {

    /**
     * The name MCAgents registers under, as named in the MCPass {@code softdepend} list.
     */
    public static final String PLUGIN_NAME = "MCAgents";

    /**
     * Prevents instantiation: this class holds a static entry point only.
     */
    private MCAgentsBridge() {
    }

    /**
     * Registers the tools with MCAgents when it is installed and running.
     * @param plugin The MCPass plugin.
     * @param tools The tools to register.
     * @return The names of the tools registered; empty when MCAgents is absent or the binding failed.
     */
    public static List<String> register(Plugin plugin, List<PluginTool> tools) {
        Logger logger = plugin.getLogger();
        Plugin agents = plugin.getServer().getPluginManager().getPlugin(PLUGIN_NAME);
        if (agents == null || !agents.isEnabled()) {
            logger.info(PLUGIN_NAME + " is not running; MCPass registers no AI tools.");
            return List.of();
        }
        try {
            Object provider = agents.getClass().getMethod("getProvider").invoke(agents);
            if (provider == null) {
                logger.warning(PLUGIN_NAME + " exposes no provider; MCPass registers no AI tools.");
                return List.of();
            }
            Class<?> toolInterface = MCAgentsToolAdapter.loadToolInterface(agents.getClass().getClassLoader());
            Method registerTool = provider.getClass().getMethod("registerTool", toolInterface);
            registerCategory(provider);
            List<String> names = new ArrayList<>(tools.size());
            for (PluginTool tool : tools) {
                registerTool.invoke(provider, MCAgentsToolAdapter.create(toolInterface, tool));
                names.add(tool.getName());
            }
            logger.info("Registered " + names.size() + " AI tool(s) with " + PLUGIN_NAME + ": "
                + String.join(", ", names) + ".");
            return List.copyOf(names);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            Throwable cause = e.getCause() == null ? e : e.getCause();
            logger.warning("Could not register MCPass's AI tools with " + PLUGIN_NAME + ": " + cause + ".");
            return List.of();
        }
    }

    /**
     * Files the tools under their own category where MCAgents supports it.
     * @param provider The MCAgents provider.
     * @throws ReflectiveOperationException When the category call itself fails.
     */
    private static void registerCategory(Object provider) throws ReflectiveOperationException {
        Method registerCategory;
        try {
            registerCategory = provider.getClass().getMethod("registerCategory", String.class, String.class);
        } catch (NoSuchMethodException e) {
            return; // an older MCAgents files the tools under the categories it knows
        }
        registerCategory.invoke(provider, PassTools.CATEGORY_ID, PassTools.CATEGORY_DESCRIPTION);
    }
}
