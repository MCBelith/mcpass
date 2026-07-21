package io.github.mcbelith.mcpass.spigotmc;

import io.github.mcbelith.mcpass.bukkit.AbstractMCPassPlugin;
import io.github.mcbelith.mcpass.bukkit.scheduler.BukkitPlatformScheduler;
import io.github.mcbelith.mcpass.bukkit.scheduler.PlatformScheduler;

/**
 * SpigotMC entry point. Installs the classic Bukkit scheduler and inherits the
 * shared bootstrap from {@link AbstractMCPassPlugin}.
 */
public class MCPassPlugin extends AbstractMCPassPlugin {

    @Override
    protected PlatformScheduler createScheduler() {
        return new BukkitPlatformScheduler(this);
    }
}
