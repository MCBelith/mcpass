package io.github.mcbelith.mcpass.tools;

import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/**
 * The changes the commands and the AI tools make to passes, implemented by the bukkit module. Each future holds the
 * answer for the person who asked; a refusal starts with {@code Error:}.
 */
public interface PassOrderPort {

    /** Gives an online player a pass the server defines. */
    CompletableFuture<String> give(String player, String passId);

    /** Gives an online player keys of a pass the server defines; whoever uses one claims the pass. */
    CompletableFuture<String> giveKey(String player, String passId, int amount);

    /** Adds points to a pass an online player owns. */
    CompletableFuture<String> givePoints(String player, String passId, int amount);

    /** Creates a pass definition; the texture may be blank. */
    CompletableFuture<String> create(String passId, String headTexture);

    /** Changes the name players see; the id stays. */
    CompletableFuture<String> rename(String passId, String name);

    /** Buys the next level of the player's own active pass. */
    CompletableFuture<String> unlock(UUID playerUuid);

    /** Makes a pass the player owns the active one. */
    CompletableFuture<String> activate(UUID playerUuid, String passId);
}
