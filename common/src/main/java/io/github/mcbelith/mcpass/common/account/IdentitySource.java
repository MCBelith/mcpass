package io.github.mcbelith.mcpass.common.account;

import java.util.Optional;
import java.util.UUID;

/**
 * Reads a player's active identity from MCIdentity, without naming any
 * MCIdentity type. The bukkit module implements it by reflection.
 */
public interface IdentitySource {

    /**
     * Reports whether MCIdentity can answer lookups yet.
     * @return True when its storage is ready.
     */
    boolean isReady();

    /**
     * Reads the identity a player has equipped.
     * @param playerUuid The player's UUID.
     * @return The identity UUID, or empty when the player has none equipped.
     */
    Optional<UUID> activeIdentityUuid(UUID playerUuid);
}
