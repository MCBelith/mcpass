package io.github.mcbelith.mcpass.bukkit;

import io.github.mcbelith.mcpass.api.db.IMCPassDB;
import io.github.mcbelith.mcpass.bukkit.commands.MCPassCommand;
import io.github.mcbelith.mcpass.bukkit.gui.PassEditorService;
import io.github.mcbelith.mcpass.bukkit.gui.PassGuiService;
import io.github.mcbelith.mcpass.bukkit.gui.PassHeadResolver;
import io.github.mcbelith.mcpass.bukkit.identity.MCIdentityBridge;
import io.github.mcbelith.mcpass.bukkit.listeners.MCPassGuiListener;
import io.github.mcbelith.mcpass.bukkit.listeners.MCPassListener;
import io.github.mcbelith.mcpass.bukkit.listeners.PassEditorListener;
import io.github.mcbelith.mcpass.bukkit.scheduler.PlatformScheduler;
import io.github.mcbelith.mcpass.bukkit.scheduler.PlatformTask;
import io.github.mcbelith.mcpass.bukkit.scheduler.Schedulers;
import io.github.mcbelith.mcpass.bukkit.tabcompleter.MCPassTabCompleter;
import io.github.mcbelith.mcpass.common.MCPassManager;
import io.github.mcbelith.mcpass.common.MCPassProvider;
import io.github.mcbelith.mcpass.common.cache.PassPageMemory;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Shared bootstrap for every platform plugin entry point.
 *
 * <p>The enable/disable lifecycle, config loading, database wiring, and command
 * and listener registration are identical across SpigotMC, PaperMC, and Folia.
 * Each platform module supplies only its scheduler via {@link #createScheduler()}
 * and extends this class with a concrete entry point.</p>
 *
 * <p>MCPass has a hard dependency on MCIdentity (declared in {@code plugin.yml}),
 * so MCIdentity is always present and initialized first; all pass data is keyed
 * by the active identity UUID resolved through it. MCIdentity is reached only
 * through {@link MCIdentityBridge}, which binds to it reflectively at enable
 * time, so no MCIdentity artifact is needed to build this project.</p>
 */
public abstract class AbstractMCPassPlugin extends JavaPlugin {

    /**
     * Milliseconds between storage initialization retries.
     */
    private static final long STORAGE_RETRY_PERIOD_MILLIS = 10_000L;

    /**
     * Whether the schema initialization has completed successfully since enable.
     */
    private volatile boolean storageInitialized;

    /**
     * Guards against overlapping initialization attempts.
     */
    private final AtomicBoolean storageInitAttemptInFlight = new AtomicBoolean();

    /**
     * The retry ticker driving initialization attempts until one succeeds.
     */
    private volatile PlatformTask storageRetryTask;

    /**
     * Default minutes an unviewed editor page is kept in memory.
     */
    private static final int DEFAULT_MEMORY_COUNTDOWN_MINUTES = 5;

    /**
     * How often expired editor pages are swept from memory, in milliseconds.
     */
    private static final long PAGE_SWEEP_PERIOD_MILLIS = 30_000L;

    /**
     * The ticker that evicts editor pages whose in-memory countdown elapsed.
     */
    private volatile PlatformTask pageSweepTask;

    /**
     * Cache of pass head textures, reloaded once the schema is initialized.
     */
    private volatile PassHeadResolver headResolver;

    /**
     * The reflective MCIdentity binding, resolved once during {@link #onEnable()}.
     */
    private volatile MCIdentityBridge identityBridge;

    /**
     * Supplies the platform specific scheduler installed during {@link #onEnable()}.
     * @return the scheduler implementation for this platform.
     */
    protected abstract PlatformScheduler createScheduler();

    /**
     * The MCIdentity binding used to resolve active identities.
     * @return The bridge, or null before enable completes or after a failed bind.
     */
    public MCIdentityBridge getIdentityBridge() {
        return identityBridge;
    }

    /**
     * Whether the storage backend schema has been initialized.
     * @return True once storage initialization has completed successfully.
     */
    public boolean isStorageInitialized() {
        return storageInitialized;
    }

    @Override
    public void onEnable() {
        Schedulers.set(createScheduler());

        saveDefaultConfig();

        if (!getConfig().getBoolean("enable", false)) {
            getLogger().warning("Plugin is disabled in config.yml. No data files were generated. Disabling...");
            getServer().getPluginManager().disablePlugin(this);
            return;
        }

        // Every pass is keyed by an active identity UUID, so a failed MCIdentity
        // bind leaves nothing MCPass can legally key data by. Stop here rather
        // than enable a plugin whose every operation would fail.
        Optional<MCIdentityBridge> optBridge = MCIdentityBridge.resolve(this);
        if (optBridge.isEmpty()) {
            getServer().getPluginManager().disablePlugin(this);
            return;
        }
        MCIdentityBridge identity = optBridge.get();
        identityBridge = identity;

        // The head resolver is created before the database so the schema-init
        // callback can populate it as soon as storage is ready.
        headResolver = new PassHeadResolver();

        setupDatabase();
        if (!MCPassProvider.hasDatabase()) {
            return; // setupDatabase disabled the plugin (unknown database type)
        }

        int successPoints = getConfig().getInt("pass.success_points", 100);
        PassGuiService guiService = new PassGuiService(this, headResolver, identity, successPoints);

        // Editor item pages are held in memory only while viewed and for a
        // configurable window afterwards; a ticker evicts the ones whose
        // countdown has elapsed.
        int memoryMinutes = Math.max(0, getConfig().getInt("GUI.in_memory_count_down", DEFAULT_MEMORY_COUNTDOWN_MINUTES));
        PassPageMemory pageMemory = new PassPageMemory(memoryMinutes * 60_000L);
        pageSweepTask = Schedulers.runAsyncAtFixedRate(
            () -> pageMemory.evictExpired(System.currentTimeMillis()),
            PAGE_SWEEP_PERIOD_MILLIS, PAGE_SWEEP_PERIOD_MILLIS);
        PassEditorService editorService = new PassEditorService(MCPassProvider.instance, headResolver, pageMemory);

        getCommand("mcpass").setExecutor(new MCPassCommand(this, guiService, editorService, identity));
        getCommand("mcpass").setTabCompleter(new MCPassTabCompleter());

        MCPassListener passListener = new MCPassListener(this, identity);
        getServer().getPluginManager().registerEvents(passListener, this);
        getServer().getPluginManager().registerEvents(new MCPassGuiListener(guiService), this);
        getServer().getPluginManager().registerEvents(new PassEditorListener(editorService), this);

        // The MCIdentity equip/unequip handlers cannot be annotated, because
        // their event types are not on the compile classpath; they are wired
        // reflectively instead.
        identity.subscribeIdentitySwaps(this,
            passListener::onIdentityEquipped,
            passListener::onIdentityUnequipped);

        getLogger().info("MCPassPlugin has been enabled!");
    }

    @Override
    public void onDisable() {
        cancelStorageRetryTask();

        PlatformTask sweep = pageSweepTask;
        if (sweep != null) {
            sweep.cancel();
            pageSweepTask = null;
        }

        if (MCPassProvider.hasDatabase()) {
            MCPassProvider.instance.shutdown();
        }

        getLogger().info("MCPassPlugin has been disabled!");
    }

    /**
     * Initializes the storage backend selected by {@code database.type} in
     * config.yml — SQLite (the default), MySQL, PostgreSQL, MongoDB, or the
     * MCPass central server.
     */
    private void setupDatabase() {
        String type = getConfig().getString("database.type", "sqlite");

        IMCPassDB database;
        try {
            database = MCPassManager.createDatabase(type, databaseOptions(type));
        } catch (IllegalArgumentException e) {
            getLogger().severe(e.getMessage() + " (supported: sqlite, mysql, postgresql, mongodb, central). Disabling...");
            getServer().getPluginManager().disablePlugin(this);
            return;
        }
        new MCPassProvider(database);

        // The ticker keeps retrying initialization until one attempt succeeds,
        // so a briefly unreachable database only delays startup instead of
        // leaving the plugin half-initialized. The first attempt runs now.
        storageRetryTask = Schedulers.runAsyncAtFixedRate(
            () -> attemptStorageInitialization(database, type),
            STORAGE_RETRY_PERIOD_MILLIS, STORAGE_RETRY_PERIOD_MILLIS);
        attemptStorageInitialization(database, type);
    }

    /**
     * Runs one attempt of the schema initialization. Attempts are skipped while
     * storage is already initialized or a previous attempt is still in flight;
     * a failed attempt is logged and retried by the ticker every ten seconds.
     * @param database The storage backend to initialize.
     * @param type The configured database type, used in log messages.
     */
    private void attemptStorageInitialization(IMCPassDB database, String type) {
        if (storageInitialized || !storageInitAttemptInFlight.compareAndSet(false, true)) {
            return;
        }
        database.initializeSchema().whenComplete((v, ex) -> {
            storageInitAttemptInFlight.set(false);
            if (ex == null) {
                storageInitialized = true;
                cancelStorageRetryTask();
                // Load pass head textures now that the definition tables exist.
                PassHeadResolver resolver = headResolver;
                if (resolver != null && MCPassProvider.hasDatabase()) {
                    resolver.reload(MCPassProvider.instance);
                }
                getLogger().info("Connected to " + type + " storage and initialized the mcpass schema");
            } else {
                getLogger().warning("Failed to initialize the " + type + " storage: " + ex.getMessage()
                    + ". Retrying in 10 seconds...");
            }
        });
    }

    /**
     * Cancels the storage initialization retry ticker if it is still armed.
     */
    private void cancelStorageRetryTask() {
        PlatformTask task = storageRetryTask;
        if (task != null) {
            task.cancel();
            storageRetryTask = null;
        }
    }

    /**
     * Collects the connection settings of the selected database type from
     * config.yml.
     * @param type The configured database type.
     * @return The connection settings passed to the backend factory.
     */
    private Map<String, Object> databaseOptions(String type) {
        String normalized = type == null ? "" : type.trim().toLowerCase();
        String sectionPath = switch (normalized) {
            case "central", "central_server" -> "central_server";
            case "postgres" -> "database.postgresql";
            case "mongo" -> "database.mongodb";
            case "mariadb" -> "database.mysql";
            default -> "database." + normalized;
        };

        ConfigurationSection section = getConfig().getConfigurationSection(sectionPath);
        Map<String, Object> options = section != null ? new HashMap<>(section.getValues(false)) : new HashMap<>();

        if (normalized.equals("sqlite")) {
            // The configured file name is relative to the plugin data folder.
            if (!getDataFolder().exists()) {
                getDataFolder().mkdirs();
            }
            String fileName = options.getOrDefault("file", "mcpass.db").toString();
            options.put("file", new File(getDataFolder(), fileName).getAbsolutePath());
        }
        return options;
    }
}
