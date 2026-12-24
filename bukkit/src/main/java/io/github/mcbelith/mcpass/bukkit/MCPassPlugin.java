package io.github.mcbelith.mcpass.bukkit;

import io.github.mcbelith.mcpass.bukkit.agents.BukkitPassToolPort;
import io.github.mcbelith.mcpass.bukkit.commands.MCPassCommand;
import io.github.mcbelith.mcpass.bukkit.commands.PassAdminCommands;
import io.github.mcbelith.mcpass.bukkit.commands.PassLevelCommands;
import io.github.mcbelith.mcpass.bukkit.economy.MCEconomyBridge;
import io.github.mcbelith.mcpass.bukkit.gui.PassDefinitionActions;
import io.github.mcbelith.mcpass.bukkit.gui.PassGuiService;
import io.github.mcbelith.mcpass.bukkit.gui.PassHeadResolver;
import io.github.mcbelith.mcpass.bukkit.gui.PassItemEditor;
import io.github.mcbelith.mcpass.bukkit.gui.PassSelectionMenu;
import io.github.mcbelith.mcpass.bukkit.listeners.MCPassGuiListener;
import io.github.mcbelith.mcpass.bukkit.listeners.MCPassListener;
import io.github.mcbelith.mcpass.bukkit.listeners.PassEditorListener;
import io.github.mcbelith.mcpass.bukkit.storage.StorageBootstrap;
import io.github.mcbelith.mcpass.bukkit.tabcompleter.MCPassTabCompleter;
import io.github.mcbelith.mcpass.bukkit.util.Replies;
import io.github.mcbelith.mcpass.common.MCPassProvider;
import io.github.mcbelith.mcpass.common.cache.PassPageMemory;
import io.github.mcbelith.mcpass.common.level.PassLevelService;
import io.github.mcbelith.mcpass.tools.PassTools;
import io.github.mcengine.mclibs.api.agent.AgentTool;
import io.github.mcengine.mclibs.bukkit.agent.AgentServices;
import io.github.mcengine.mclibs.bukkit.scheduler.PlatformScheduler;
import io.github.mcengine.mclibs.bukkit.scheduler.PlatformSchedulers;
import io.github.mcengine.mclibs.bukkit.scheduler.PlatformTask;
import org.bukkit.event.Listener;
import org.bukkit.plugin.ServicePriority;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.List;

/**
 * The MCPass plugin on SpigotMC, PaperMC and Folia.
 *
 * <p>Every pass belongs to the player's own account: the account type
 * {@code player} and the player's UUID.</p>
 */
public final class MCPassPlugin extends JavaPlugin {

    private static final int DEFAULT_MEMORY_COUNTDOWN_MINUTES = 5;
    private static final long PAGE_SWEEP_PERIOD_MILLIS = 30_000L;

    /** Null while the plugin is switched off in config.yml. */
    private StorageBootstrap storage;
    private PlatformTask pageSweep;
    private PassLevelService levels;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        if (!getConfig().getBoolean("enable", false)) {
            getLogger().warning("Plugin is disabled in config.yml. No data files were generated. Disabling...");
            getServer().getPluginManager().disablePlugin(this);
            return;
        }

        PlatformScheduler scheduler = PlatformSchedulers.create(this);
        try {
            storage = StorageBootstrap.create(this, scheduler);
        } catch (IllegalArgumentException e) {
            getLogger().severe(e.getMessage()
                + " (supported: sqlite, mysql, postgresql, mongodb, central). Disabling...");
            getServer().getPluginManager().disablePlugin(this);
            return;
        }
        levels = new PassLevelService(storage.database(), new MCEconomyBridge(this));
        MCPassProvider passes = new MCPassProvider(storage.database(), levels);
        PassHeadResolver heads = new PassHeadResolver();
        storage.start(() -> heads.reload(passes));

        enableFeatures(scheduler, passes, heads);
        registerAgentTools(passes);
        getServer().getServicesManager().register(MCPassProvider.class, passes, this, ServicePriority.Normal);
        getLogger().info("MCPassPlugin has been enabled!");
    }

    @Override
    public void onDisable() {
        getServer().getServicesManager().unregisterAll(this);
        if (pageSweep != null) {
            pageSweep.cancel();
        }
        if (levels != null) {
            levels.close();
        }
        if (storage != null) {
            storage.close();
        }
        getLogger().info("MCPassPlugin has been disabled!");
    }

    private void enableFeatures(PlatformScheduler scheduler, MCPassProvider passes, PassHeadResolver heads) {
        int memoryMinutes = getConfig().getInt("GUI.in_memory_count_down", DEFAULT_MEMORY_COUNTDOWN_MINUTES);
        PassPageMemory pages = new PassPageMemory(Math.max(0, memoryMinutes) * 60_000L);
        pageSweep = scheduler.runAsyncTimer(() -> pages.evictExpired(System.currentTimeMillis()),
            PAGE_SWEEP_PERIOD_MILLIS, PAGE_SWEEP_PERIOD_MILLIS);

        Replies replies = new Replies(getLogger(), scheduler);
        PassGuiService menu = new PassGuiService(scheduler, passes, heads, replies,
            getConfig().getInt("pass.success_points", 100));
        PassDefinitionActions definitions = new PassDefinitionActions(passes, heads, replies);
        PassItemEditor editor = new PassItemEditor(scheduler, passes, definitions, pages, replies);
        PassSelectionMenu selection = new PassSelectionMenu(scheduler, passes, heads, replies);

        getCommand("mcpass").setExecutor(new MCPassCommand(this, scheduler, passes, replies, menu,
            new PassAdminCommands(this, scheduler, definitions, editor, selection),
            new PassLevelCommands(passes, replies)));
        getCommand("mcpass").setTabCompleter(new MCPassTabCompleter());
        for (Listener listener : List.of(new MCPassListener(this, passes, replies), new MCPassGuiListener(menu),
                new PassEditorListener(selection, editor))) {
            getServer().getPluginManager().registerEvents(listener, this);
        }
    }

    /** Offers the read-only AI tools to MCAgents, when it is running. */
    private void registerAgentTools(MCPassProvider passes) {
        AgentServices.find(this).ifPresent(service ->
            service.registerCategory(PassTools.CATEGORY_ID, PassTools.CATEGORY_DESCRIPTION));
        List<AgentTool> tools = PassTools.all(new BukkitPassToolPort(this, passes));
        AgentServices.register(this, tools);
    }
}
