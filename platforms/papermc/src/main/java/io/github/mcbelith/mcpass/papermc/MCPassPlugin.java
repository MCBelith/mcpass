package io.github.mcbelith.mcpass.papermc;

import io.github.mcbelith.mcpass.bukkit.AbstractMCPassPlugin;
import io.github.mcbelith.mcpass.bukkit.scheduler.BukkitPlatformScheduler;
import io.github.mcbelith.mcpass.bukkit.scheduler.PlatformScheduler;

/**
 * PaperMC entry point. Installs the classic Bukkit scheduler and inherits the
 * shared bootstrap from {@link AbstractMCPassPlugin}.
 */
public class MCPassPlugin extends AbstractMCPassPlugin {

    @Override
    protected PlatformScheduler createScheduler() {
        return new BukkitPlatformScheduler(this);
    }
}
