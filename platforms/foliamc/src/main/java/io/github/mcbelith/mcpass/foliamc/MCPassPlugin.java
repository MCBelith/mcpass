package io.github.mcbelith.mcpass.foliamc;

import io.github.mcbelith.mcpass.bukkit.AbstractMCPassPlugin;
import io.github.mcbelith.mcpass.bukkit.scheduler.PlatformScheduler;
import io.github.mcbelith.mcpass.foliamc.scheduler.FoliaPlatformScheduler;

/**
 * Folia entry point. Installs the region aware scheduler and inherits the shared
 * bootstrap from {@link AbstractMCPassPlugin}.
 */
public class MCPassPlugin extends AbstractMCPassPlugin {

    @Override
    protected PlatformScheduler createScheduler() {
        return new FoliaPlatformScheduler(this);
    }
}
