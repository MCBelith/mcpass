package io.github.mcbelith.mcpass.bukkit.gui;

import io.github.mcbelith.mcpass.bukkit.util.Replies;
import io.github.mcbelith.mcpass.common.MCPassProvider;
import org.bukkit.command.CommandSender;

import java.util.concurrent.CompletableFuture;

/**
 * Creates passes and sets their heads, in storage and in the menus.
 */
public final class PassDefinitionActions {

    private final MCPassProvider passes;
    private final PassHeadResolver heads;
    private final Replies replies;

    /**
     * Creates the actions.
     * @param passes The pass storage facade.
     * @param heads The heads the menus show.
     * @param replies Sends answers from any thread.
     */
    public PassDefinitionActions(MCPassProvider passes, PassHeadResolver heads, Replies replies) {
        this.passes = passes;
        this.heads = heads;
        this.replies = replies;
    }

    /**
     * Creates a pass, unless it exists, and tells the sender.
     * @param sender The sender.
     * @param passId The pass id.
     * @param headTexture The Base64 texture value, blank for a plain head.
     */
    public void create(CommandSender sender, String passId, String headTexture) {
        passes.getPassDefinition(passId).thenAccept(existing -> {
            if (existing.isPresent()) {
                replies.send(sender, "§cPass §f" + passId + " §calready exists.");
                return;
            }
            save(passId, headTexture).thenRun(() -> replies.send(sender, "§aCreated pass §f" + passId
                + (headTexture.isBlank() ? " §awith the default head." : " §awith a custom head.")))
                .exceptionally(ex -> {
                    replies.send(sender, "§cCould not create the pass. Please try again.");
                    return null;
                });
        });
    }

    /**
     * Sets the head texture of a pass and tells the sender.
     * @param sender The sender.
     * @param passId The pass id.
     * @param headTexture The Base64 texture value.
     */
    public void setTexture(CommandSender sender, String passId, String headTexture) {
        save(passId, headTexture)
            .thenRun(() -> replies.send(sender, "§aSet the head texture for pass §f" + passId + "§a."))
            .exceptionally(ex -> {
                replies.send(sender, "§cCould not save the pass texture.");
                return null;
            });
    }

    /**
     * Saves a pass's head texture, and shows it in the menus once saved.
     * @param passId The pass id.
     * @param headTexture The Base64 texture value, blank for a plain head.
     * @return A future that completes when saved.
     */
    CompletableFuture<Void> save(String passId, String headTexture) {
        return passes.savePassDefinition(passId, headTexture).thenRun(() -> heads.put(passId, headTexture));
    }
}
