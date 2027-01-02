package io.github.mcbelith.mcpass.bukkit;

import io.github.mcbelith.mcpass.bukkit.agents.BukkitPassToolPort;
import io.github.mcbelith.mcpass.bukkit.agents.PlayerPasses;
import io.github.mcbelith.mcpass.bukkit.commands.MCPassCommand;
import io.github.mcbelith.mcpass.bukkit.commands.PassAdminCommands;
import io.github.mcbelith.mcpass.bukkit.commands.PassLevelCommands;
import io.github.mcbelith.mcpass.bukkit.commands.PassOrders;
import io.github.mcbelith.mcpass.bukkit.commands.PassPermissions;
import io.github.mcbelith.mcpass.bukkit.commands.PassRewardCommands;
import io.github.mcbelith.mcpass.bukkit.economy.MCEconomyBridge;
import io.github.mcbelith.mcpass.bukkit.gui.PassDefinitionActions;
import io.github.mcbelith.mcpass.bukkit.gui.PassGuiService;
import io.github.mcbelith.mcpass.bukkit.gui.PassHeadResolver;
import io.github.mcbelith.mcpass.bukkit.gui.PassItemEditor;
import io.github.mcbelith.mcpass.bukkit.gui.PassSelectionMenu;
import io.github.mcbelith.mcpass.bukkit.gui.RewardMenu;
import io.github.mcbelith.mcpass.bukkit.listeners.MCPassGuiListener;
import io.github.mcbelith.mcpass.bukkit.listeners.MCPassListener;
import io.github.mcbelith.mcpass.bukkit.listeners.PassEditorListener;
import io.github.mcbelith.mcpass.bukkit.reward.PassRewardOrders;
import io.github.mcbelith.mcpass.bukkit.reward.PassTaskListener;
import io.github.mcbelith.mcpass.bukkit.reward.PlayerRewardHands;
import io.github.mcbelith.mcpass.bukkit.reward.RewardItems;
import io.github.mcbelith.mcpass.bukkit.reward.TaskClock;
import io.github.mcbelith.mcpass.bukkit.reward.WantedItems;
import io.github.mcbelith.mcpass.bukkit.storage.StorageBootstrap;
import io.github.mcbelith.mcpass.bukkit.tabcompleter.MCPassTabCompleter;
import io.github.mcbelith.mcpass.bukkit.util.Replies;
import io.github.mcbelith.mcpass.common.MCPassProvider;
import io.github.mcbelith.mcpass.common.PassServices;
import io.github.mcbelith.mcpass.common.cache.PassPageMemory;
import io.github.mcbelith.mcpass.common.reward.RewardCost;
import io.github.mcbelith.mcpass.tools.PassRewardTools;
import io.github.mcbelith.mcpass.tools.PassTools;
import io.github.mcengine.mclibs.api.account.Account;
import io.github.mcengine.mclibs.api.agent.AgentTool;
import io.github.mcengine.mclibs.bukkit.agent.AgentCommands;
import io.github.mcengine.mclibs.bukkit.agent.AgentServices;
import io.github.mcengine.mclibs.bukkit.agent.PlayerLookupTool;
import io.github.mcengine.mclibs.bukkit.log.PluginLogs;
import io.github.mcengine.mclibs.bukkit.message.Messages;
import io.github.mcengine.mclibs.bukkit.message.PlayerAlerts;
import io.github.mcengine.mclibs.bukkit.scheduler.PlatformScheduler;
import io.github.mcengine.mclibs.bukkit.scheduler.PlatformSchedulers;
import io.github.mcengine.mclibs.bukkit.scheduler.PlatformTask;
import io.github.mcengine.mclibs.bukkit.settings.PluginSettings;
import io.github.mcengine.mclibs.bukkit.version.PluginVersions;
import org.bukkit.event.Listener;
import org.bukkit.plugin.ServicePriority;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import org.bukkit.ChatColor;

/**
 * The MCPass plugin on SpigotMC, PaperMC and Folia.
 *
 * <p>Every pass belongs to the player's own account: the account type
 * {@code player} and the player's UUID.</p>
 */
final class MCPassLifecycle {

    private static final String DEFAULT_COST = "points:1000";
    private static final int DEFAULT_MEMORY_COUNTDOWN_MINUTES = 5;

    private final JavaPlugin plugin;

    private static final long PAGE_SWEEP_PERIOD_MILLIS = 30_000L;

    /** Null until the plugin started. */
    private StorageBootstrap storage;
    private PlatformTask pageSweep;
    private PassServices services;
    private TaskClock clock;
    private volatile RewardItems items;
    private PassOrders orders;
    private PassRewardOrders rewardOrders;

    /**
     * @param plugin The plugin this starts and stops.
     */
    MCPassLifecycle(JavaPlugin plugin) {
        this.plugin = plugin;
    }

    /** Starts the plugin. */
    void start() {
        PluginSettings.load(plugin, DefaultSettings.YAML);

        PlatformScheduler scheduler = PlatformSchedulers.create(plugin);
        try {
            storage = StorageBootstrap.create(plugin, scheduler);
        } catch (IllegalArgumentException e) {
            plugin.getLogger().severe("MCPass does not start, check the settings: " + e.getMessage());
            plugin.getServer().getPluginManager().disablePlugin(plugin);
            return;
        }
        int memoryMinutes = plugin.getConfig().getInt("GUI.in_memory_count_down", DEFAULT_MEMORY_COUNTDOWN_MINUTES);
        PassPageMemory pages = new PassPageMemory(Math.max(0, memoryMinutes) * 60_000L);
        pageSweep = scheduler.runAsyncTimer(() -> pages.evictExpired(System.currentTimeMillis()),
            PAGE_SWEEP_PERIOD_MILLIS, PAGE_SWEEP_PERIOD_MILLIS);
        // The items are read through the API, which exists only after the hands that give them out.
        PlayerRewardHands hands = new PlayerRewardHands(plugin.getServer(), scheduler, (pass, page) -> items.read(pass, page));
        services = new PassServices(storage.database(), storage.rewards(), new MCEconomyBridge(plugin), hands,
            PluginLogs.of(plugin), defaultCost());
        MCPassProvider passes = services.provider();
        items = new RewardItems(passes, pages);
        PassHeadResolver heads = new PassHeadResolver();
        // Players are online already when the plugin starts late, or when the storage needed another try.
        storage.start(() -> heads.reload(passes).thenCompose(read -> CompletableFuture.allOf(
            plugin.getServer().getOnlinePlayers().stream().map(player ->
                services.tracker().track(Account.player(player.getUniqueId()))).toArray(CompletableFuture[]::new))));

        enableFeatures(scheduler, passes, heads, pages);
        clock = new TaskClock(plugin.getServer(), scheduler, passes, services.tracker(), plugin.getLogger());
        registerAgentTools(passes);
        plugin.getServer().getServicesManager().register(MCPassProvider.class, passes, plugin, ServicePriority.Normal);
        plugin.getLogger().info("MCPassPlugin has been enabled!");
    }

    /** Stops the plugin, also after a refused or failed start. */
    void stop() {
        plugin.getServer().getServicesManager().unregisterAll(plugin);
        if (pageSweep != null) {
            pageSweep.cancel();
        }
        if (clock != null) {
            clock.stop();
        }
        if (services != null) {
            services.close();
        }
        if (storage != null) {
            storage.close();
        }
        plugin.getLogger().info("MCPassPlugin has been disabled!");
    }

    /** A mistake in the setting must not make every reward free, so the default counts then. */
    private String defaultCost() {
        String cost = plugin.getConfig().getString("rewards.default_cost", DEFAULT_COST);
        try {
            return RewardCost.parse(cost).toString();
        } catch (IllegalArgumentException e) {
            plugin.getLogger().warning("rewards.default_cost is not used, " + DEFAULT_COST + " is: " + e.getMessage());
            return DEFAULT_COST;
        }
    }

    private void enableFeatures(PlatformScheduler scheduler, MCPassProvider passes, PassHeadResolver heads,
                                PassPageMemory pages) {
        Replies replies = new Replies(plugin.getLogger(), scheduler);
        RewardMenu rewardMenu = new RewardMenu(scheduler, passes, items, heads, replies);
        PassGuiService menu = new PassGuiService(scheduler, passes, heads, replies, rewardMenu,
            plugin.getConfig().getInt("pass.success_points", 100));
        PassDefinitionActions definitions = new PassDefinitionActions(passes, heads, replies);
        PassItemEditor editor = new PassItemEditor(scheduler, passes, definitions, pages, replies);
        PassSelectionMenu selection = new PassSelectionMenu(scheduler, passes, heads, replies);

        orders = new PassOrders(plugin, passes, heads, scheduler, PluginLogs.of(plugin),
            new PlayerAlerts(plugin, Messages.of(ChatColor.AQUA, "MCPass")));
        rewardOrders = new PassRewardOrders(new WantedItems(plugin.getServer(), scheduler), passes, orders, items, heads, pages);
        plugin.getCommand("mcpass").setExecutor(new MCPassCommand(plugin, scheduler, passes, replies, menu,
            new PassAdminCommands(plugin, scheduler, definitions, editor, selection, orders, replies),
            new PassLevelCommands(passes, replies), new PassRewardCommands(rewardOrders, rewardMenu, replies)));
        plugin.getCommand("mcpass").setTabCompleter(new MCPassTabCompleter(passes::isEconomyAvailable, heads::ids));
        PluginVersions.enable(plugin, "mcpass", PassPermissions.VERSION);
        AgentCommands.enable(plugin, "mcpass", "mcpass");
        PluginLogs.enable(plugin, "mcpass", "mcpass");
        for (Listener listener : List.of(new MCPassListener(plugin, passes, replies, scheduler, PluginLogs.of(plugin)), new MCPassGuiListener(menu, rewardMenu),
                new PassTaskListener(passes, services.tracker(), scheduler, plugin.getLogger()),
                new PassEditorListener(selection, editor))) {
            plugin.getServer().getPluginManager().registerEvents(listener, plugin);
        }
    }

    /** Offers the AI tools to MCAgents, when it is running. */
    private void registerAgentTools(MCPassProvider passes) {
        AgentServices.find(plugin).ifPresent(service ->
            service.registerCategory(PassTools.CATEGORY_ID, PassTools.CATEGORY_DESCRIPTION));
        List<AgentTool> tools = new ArrayList<>(PassTools.all(new BukkitPassToolPort(plugin, passes)));
        tools.addAll(PassTools.orders(orders));
        tools.addAll(PassRewardTools.all(rewardOrders));
        tools.add(PlayerLookupTool.of(plugin.getServer(), "mcpass_get_player_passes",
            "Read the passes one player owns: which is active, points, level, when each ends and the rewards unlocked.",
            PassTools.CATEGORY_ID, "mcpass.tool.mcpass_get_player_passes", new PlayerPasses(passes)::describe));
        AgentServices.register(plugin, tools);
    }
}
