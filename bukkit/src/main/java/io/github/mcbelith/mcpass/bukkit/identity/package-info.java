/**
 * The MCIdentity integration boundary.
 *
 * <p>Everything MCPass knows about MCIdentity lives here. The rest of the code
 * base talks to {@link io.github.mcbelith.mcpass.bukkit.identity.MCIdentityBridge}
 * and {@link io.github.mcbelith.mcpass.bukkit.identity.ActiveIdentity}, never to
 * an MCIdentity type, so the project builds with no MCIdentity artifact on the
 * compile classpath. MCIdentity is optional: {@link
 * io.github.mcbelith.mcpass.bukkit.identity.AccountBinding} picks identity
 * accounts when it is bound and player accounts when it is absent.</p>
 */
package io.github.mcbelith.mcpass.bukkit.identity;
