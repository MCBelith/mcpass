package io.github.mcbelith.mcpass.bukkit.util;

import io.github.mcengine.mclibs.bukkit.scheduler.PlatformScheduler;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

/**
 * Sends messages from any thread: a player's on the thread that owns them, and
 * only while they are online.
 */
public final class Replies {

    private final PlatformScheduler scheduler;

    /**
     * Creates the sender.
     * @param scheduler Reaches the thread that owns a player.
     */
    public Replies(PlatformScheduler scheduler) {
        this.scheduler = scheduler;
    }

    /**
     * Sends a message.
     * @param sender The recipient.
     * @param text The message.
     */
    public void send(CommandSender sender, String text) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage(text);
            return;
        }
        scheduler.runForEntity(player, () -> {
            if (player.isOnline()) {
                player.sendMessage(text);
            }
        });
    }
}
