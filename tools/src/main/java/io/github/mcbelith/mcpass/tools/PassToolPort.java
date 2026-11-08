package io.github.mcbelith.mcpass.tools;

import io.github.mcbelith.mcpass.api.model.Account;
import io.github.mcbelith.mcpass.api.model.MCPass;
import io.github.mcbelith.mcpass.api.model.MCPassDefinition;

import java.util.Collection;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/**
 * What the tools need from the running server, implemented by the bukkit
 * module so this module stays free of platform types.
 */
public interface PassToolPort {

    /**
     * Reports whether a player is online on this server.
     * @param playerUuid The player's UUID.
     * @return A future holding true when the player is online.
     */
    CompletableFuture<Boolean> isOnlinePlayer(UUID playerUuid);

    /**
     * Turns a player into their pass account.
     * @param playerUuid The player's UUID.
     * @return A future holding the account, or the reason there is none.
     */
    CompletableFuture<AccountAnswer> playerAccount(UUID playerUuid);

    /**
     * Reads every pass an account owns.
     * @param account The owning account.
     * @return A future holding the passes.
     */
    CompletableFuture<Collection<MCPass>> passes(Account account);

    /**
     * Reads an account's active pass.
     * @param account The owning account.
     * @return A future holding the active pass, if any.
     */
    CompletableFuture<Optional<MCPass>> activePass(Account account);

    /**
     * Reads every pass definition on the server.
     * @return A future holding the definitions.
     */
    CompletableFuture<Collection<MCPassDefinition>> definitions();

    /**
     * A player's pass account, or why they have none.
     *
     * @param account The account, or null.
     * @param problem Why there is no account, or null when there is one.
     */
    record AccountAnswer(Account account, String problem) {
    }
}
