/**
 * In-memory retention for editor item pages.
 *
 * <p>{@link io.github.mcbelith.mcpass.common.cache.PassPageMemory} keeps only the
 * pages an operator is actually looking at in memory, rather than every page of
 * every pass, and drops a page a configurable number of minutes after the last
 * viewer leaves it — resetting that countdown whenever a viewer returns.</p>
 */
package io.github.mcbelith.mcpass.common.cache;
