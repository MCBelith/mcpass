package io.github.mcbelith.mcpass.common.db;

import java.util.concurrent.CompletableFuture;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Answers a storage call that failed with a neutral value, after logging why.
 */
public final class StorageFallback {

    private static final Logger LOGGER = Logger.getLogger(StorageFallback.class.getName());

    private StorageFallback() {
    }

    /**
     * Replaces a failure with a value.
     * @param call The storage call.
     * @param fallback The value to answer when it fails.
     * @param <T> The value type.
     * @return A future that does not fail.
     */
    public static <T> CompletableFuture<T> or(CompletableFuture<T> call, T fallback) {
        return call.exceptionally(error -> {
            LOGGER.log(Level.WARNING, "A pass storage call failed", error);
            return fallback;
        });
    }
}
