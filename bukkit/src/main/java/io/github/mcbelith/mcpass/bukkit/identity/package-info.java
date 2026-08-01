/**
 * The MCIdentity integration boundary.
 *
 * <p>Everything MCPass knows about MCIdentity lives here. The rest of the code
 * base talks to {@link io.github.mcbelith.mcpass.bukkit.identity.MCIdentityBridge}
 * and {@link io.github.mcbelith.mcpass.bukkit.identity.ActiveIdentity}, never to
 * an MCIdentity type, so the project builds with no MCIdentity artifact on the
 * compile classpath.</p>
 */
package io.github.mcbelith.mcpass.bukkit.identity;
