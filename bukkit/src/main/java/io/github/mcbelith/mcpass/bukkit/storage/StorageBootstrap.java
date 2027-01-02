package io.github.mcbelith.mcpass.bukkit.storage;

import io.github.mcbelith.mcpass.api.db.IMCPassDB;
import io.github.mcbelith.mcpass.api.db.PassRewardStore;
import io.github.mcbelith.mcpass.common.MCPassManager;
import io.github.mcbelith.mcpass.common.PassLogEntries;
import io.github.mcengine.mclibs.bukkit.log.PluginLogs;
import io.github.mcengine.mclibs.bukkit.scheduler.PlatformScheduler;
import io.github.mcengine.mclibs.bukkit.scheduler.PlatformTask;
import io.github.mcengine.mclibs.common.log.PluginLog;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.plugin.Plugin;

import java.io.File;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Supplier;
import java.util.logging.Logger;

/**
 * Opens the storage {@code database.type} selects, sets its schema up, trying
 * again every ten seconds until that works, and closes it.
 */
public final class StorageBootstrap {

    private static final long RETRY_PERIOD_MILLIS = 10_000L;

    private final Logger logger;
    private final PlatformScheduler scheduler;
    private final String type;
    private final IMCPassDB database;
    private final PassRewardStore rewards;
    private final AtomicBoolean attemptRunning = new AtomicBoolean();
    private volatile boolean ready;
    private volatile PlatformTask retry;

    StorageBootstrap(Logger logger, PlatformScheduler scheduler, String type, IMCPassDB database,
                     PassRewardStore rewards) {
        this.logger = logger;
        this.scheduler = scheduler;
        this.type = type;
        this.database = database;
        this.rewards = rewards;
    }

    /**
     * Opens the configured storage without connecting yet.
     * @param plugin The MCPass plugin.
     * @param scheduler Runs the retries.
     * @return The storage.
     * @throws IllegalArgumentException When the settings name an unknown type or a refused server.
     */
    public static StorageBootstrap create(Plugin plugin, PlatformScheduler scheduler) {
        String type = plugin.getConfig().getString("database.type", "sqlite");
        IMCPassDB database = MCPassManager.createDatabase(type, options(plugin, type));
        PluginLog log = PluginLogs.of(plugin);
        return new StorageBootstrap(plugin.getLogger(), scheduler, type,
            log.observe(IMCPassDB.class, database, PassLogEntries::describe),
            log.observe(PassRewardStore.class, database.rewards(), PassLogEntries::describe));
    }

    /**
     * Gets the storage the provider and the level sales work on.
     * @return The backend.
     */
    public IMCPassDB database() {
        return database;
    }

    /** {@return the storage of the rewards, whose changes are logged} */
    public PassRewardStore rewards() {
        return rewards;
    }

    /**
     * Sets the schema up now, and again every ten seconds until it works.
     * @param warmUp Reads what the plugin keeps in memory once the schema is
     *               ready. When it fails, the whole step is tried again.
     */
    public void start(Supplier<CompletableFuture<Void>> warmUp) {
        retry = scheduler.runAsyncTimer(() -> attempt(warmUp), RETRY_PERIOD_MILLIS, RETRY_PERIOD_MILLIS);
        attempt(warmUp);
    }

    /** Stops the retries and closes the storage. */
    public void close() {
        cancelRetry();
        database.shutdown();
    }

    private void attempt(Supplier<CompletableFuture<Void>> warmUp) {
        if (ready || !attemptRunning.compareAndSet(false, true)) {
            return;
        }
        database.initializeSchema().thenCompose(done -> rewards.initializeRewards()).thenCompose(done -> warmUp.get()).whenComplete((done, error) -> {
            attemptRunning.set(false);
            if (error == null) {
                ready = true;
                cancelRetry();
                logger.info("Connected to " + type + " storage and initialized the mcpass schema");
            } else {
                logger.warning("Failed to initialize the " + type + " storage: " + error.getMessage()
                    + ". Retrying in 10 seconds...");
            }
        });
    }

    private void cancelRetry() {
        PlatformTask task = retry;
        if (task != null) {
            task.cancel();
        }
    }

    /** Reads the settings of a database type; SQLite's file is inside the data folder. */
    private static Map<String, Object> options(Plugin plugin, String type) {
        String normalized = type.trim().toLowerCase(Locale.ROOT);
        ConfigurationSection section = plugin.getConfig().getConfigurationSection(switch (normalized) {
            case "central", "central_server" -> "central_server";
            case "postgres" -> "database.postgresql";
            case "mongo" -> "database.mongodb";
            case "mariadb" -> "database.mysql";
            default -> "database." + normalized;
        });
        Map<String, Object> options = section == null ? new HashMap<>() : new HashMap<>(section.getValues(false));
        if (normalized.equals("sqlite")) {
            plugin.getDataFolder().mkdirs();
            options.put("file", new File(plugin.getDataFolder(),
                options.getOrDefault("file", "mcpass.db").toString()).getAbsolutePath());
        }
        return options;
    }
}
