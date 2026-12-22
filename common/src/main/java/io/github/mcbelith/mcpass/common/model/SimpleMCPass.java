package io.github.mcbelith.mcpass.common.model;

import io.github.mcbelith.mcpass.api.model.MCPass;
import io.github.mcengine.mclibs.api.account.Account;

import java.time.Instant;

/**
 * The {@link MCPass} every storage backend answers with.
 *
 * @param getId The database row id, or {@code -1} when the backend has none.
 * @param getAccount The owning account.
 * @param getMcpassId The pass definition code.
 * @param isActive Whether this is the account's active pass.
 * @param getPoints The progress points.
 * @param getTimeEnd The expiry, or {@code null} for none.
 * @param getLevel The level reached, never below zero.
 */
public record SimpleMCPass(long getId, Account getAccount, String getMcpassId, boolean isActive, int getPoints,
                           Instant getTimeEnd, int getLevel) implements MCPass {

    /** Reads a negative level as 0. */
    public SimpleMCPass {
        getLevel = Math.max(0, getLevel);
    }
}
