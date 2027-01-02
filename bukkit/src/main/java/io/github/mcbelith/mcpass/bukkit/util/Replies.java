package io.github.mcbelith.mcpass.bukkit.util;

import io.github.mcengine.mclibs.bukkit.scheduler.PlatformScheduler;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.concurrent.CompletableFuture;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Sends messages from any thread: a player's on the thread that owns them, and
 * only while they are online.
 */
public final class Replies {

    private final Logger logger;
    private final PlatformScheduler scheduler;

    /**
     * Creates the sender.
     * @param logger Records the cause of a failure.
     * @param scheduler Reaches the thread that owns a player.
     */
    public Replies(Logger logger, PlatformScheduler scheduler) {
        this.logger = logger;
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

    /**
     * Sends the answer of an order, which an AI tool gives the same way.
     * @param sender The recipient.
     * @param answer The answer; one that starts with {@code Error:} is a refusal.
     */
    public void answer(CommandSender sender, CompletableFuture<String> answer) {
        reportFailure(sender, "§cThat did not work. Please try again.", answer.thenAccept(text ->
            send(sender, text.startsWith("Error: ") ? "§c" + text.substring(7) : "§a" + text)));
    }

    /**
     * Tells a sender when work they asked for fails, and logs why.
     * @param sender The recipient.
     * @param text The message.
     * @param work The work.
     */
    public void reportFailure(CommandSender sender, String text, CompletableFuture<?> work) {
        work.exceptionally(error -> {
            logger.log(Level.WARNING, "A pass request of " + sender.getName() + " failed", error);
            send(sender, text);
            return null;
        });
    }
}
