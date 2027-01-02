package io.github.mcbelith.mcpass.bukkit.reward;

import io.github.mcbelith.mcpass.common.MCPassProvider;
import io.github.mcbelith.mcpass.common.reward.PassTaskTracker;
import io.github.mcbelith.mcpass.common.reward.TaskType;
import io.github.mcengine.mclibs.api.account.Account;
import io.github.mcengine.mclibs.bukkit.scheduler.PlatformScheduler;
import io.github.mcengine.mclibs.bukkit.scheduler.PlatformTask;
import org.bukkit.Server;

import java.util.logging.Level;
import java.util.logging.Logger;

/** Every minute counts the minute each player was online and saves what they did; now and then reads the tasks again. */
public final class TaskClock {

    private static final long MINUTE_MILLIS = 60_000L;

    /** Another server that shares the database may have changed a pass. */
    private static final int MINUTES_BETWEEN_READS = 5;

    private final Server server;
    private final MCPassProvider passes;
    private final PassTaskTracker tracker;
    private final Logger logger;
    private final PlatformTask task;
    private int minutes;

    /**
     * Starts the clock.
     * @param server Knows who is online.
     * @param scheduler Runs it.
     * @param passes Counts.
     * @param tracker Saves and reads.
     * @param logger Where a failure is reported.
     */
    public TaskClock(Server server, PlatformScheduler scheduler, MCPassProvider passes, PassTaskTracker tracker,
                     Logger logger) {
        this.server = server;
        this.passes = passes;
        this.tracker = tracker;
        this.logger = logger;
        this.task = scheduler.runAsyncTimer(this::tick, MINUTE_MILLIS, MINUTE_MILLIS);
    }

    /** Stops the clock. */
    public void stop() {
        task.cancel();
    }

    private void tick() {
        server.getOnlinePlayers().forEach(player ->
            passes.countTask(Account.player(player.getUniqueId()), TaskType.PLAY_MINUTES, "", 1));
        minutes++;
        (minutes % MINUTES_BETWEEN_READS == 0 ? tracker.reloadAll() : tracker.flushAll()).exceptionally(error -> {
            logger.log(Level.WARNING, "Could not read the tasks of the active passes", error);
            return null;
        });
    }
}
