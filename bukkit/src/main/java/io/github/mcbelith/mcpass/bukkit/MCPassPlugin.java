package io.github.mcbelith.mcpass.bukkit;

import org.bukkit.plugin.java.JavaPlugin;

/**
 * The class the server loads. It only hands the server's calls to {@link MCPassLifecycle};
 * the API of the plugin is {@code MCPassProvider}.
 */
public final class MCPassPlugin extends JavaPlugin {

    private MCPassLifecycle lifecycle;

    @Override
    public void onEnable() {
        lifecycle = new MCPassLifecycle(this);
        lifecycle.start();
    }

    @Override
    public void onDisable() {
        lifecycle.stop();
    }
}
