package io.github.mcbelith.mcpass.bukkit.identity;

import java.util.UUID;

/**
 * The identity a player currently has equipped, as read from MCIdentity's RAM
 * session cache through {@link MCIdentityBridge}.
 *
 * <p>This is MCPass's own local model of an active identity. MCIdentity's
 * {@code ActiveIdentitySession} is never referenced as a compile-time type, so
 * the bridge copies the two fields MCPass needs into this record and MCPass code
 * never touches a reflective value directly.</p>
 *
 * @param identityUuid The UUID of the equipped identity. Every pass is keyed by
 *                     this value, never by the player's base UUID.
 * @param professionCode The system code of the identity's profession, or null
 *                       when MCIdentity reports no key for the session.
 */
public record ActiveIdentity(UUID identityUuid, String professionCode) {
}
