package io.github.mcbelith.mcpass.common;

import io.github.mcbelith.mcpass.api.db.IMCPassDB;
import io.github.mcbelith.mcpass.common.central.MCPassCentralServer;
import io.github.mcbelith.mcpass.common.db.MongoDB;
import io.github.mcbelith.mcpass.common.db.MySQLDB;
import io.github.mcbelith.mcpass.common.db.PostgreSQLDB;
import io.github.mcbelith.mcpass.common.db.SQLiteDB;

import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * In-memory state and the storage backend factory for MCPass.
 *
 * <p>Mirrors MCIdentity's {@code MCIdentityManager}: it owns the
 * {@code database.type} backend factory {@link #createDatabase(String, Map)} and
 * a small RAM cache of each identity's active pass, so hot-path lookups avoid a
 * database round trip.</p>
 */
public final class MCPassManager {

    /**
     * RAM cache mapping an identity UUID to the code of its active pass.
     */
    private static final Map<UUID, String> ACTIVE_PASS_BY_IDENTITY = new ConcurrentHashMap<>();

    private MCPassManager() {
    }

    /**
     * Builds the storage backend selected by {@code database.type}.
     * @param type The configured database type (sqlite, mysql, postgresql,
     *             mongodb, or central).
     * @param options The connection settings for the selected backend.
     * @return The constructed backend.
     * @throws IllegalArgumentException If the type is unknown.
     */
    public static IMCPassDB createDatabase(String type, Map<String, Object> options) {
        String normalized = type == null ? "" : type.trim().toLowerCase(Locale.ROOT);
        return switch (normalized) {
            case "sqlite" -> new SQLiteDB(
                stringOption(options, "file", "mcpass.db"));
            case "mysql", "mariadb" -> new MySQLDB(
                stringOption(options, "host", "localhost"),
                intOption(options, "port", 3306),
                stringOption(options, "database", "mcpass"),
                stringOption(options, "username", "root"),
                stringOption(options, "password", ""));
            case "postgresql", "postgres" -> new PostgreSQLDB(
                stringOption(options, "host", "localhost"),
                intOption(options, "port", 5432),
                stringOption(options, "database", "mcpass"),
                stringOption(options, "username", "postgres"),
                stringOption(options, "password", ""));
            case "mongodb", "mongo" -> new MongoDB(
                stringOption(options, "uri", "mongodb://localhost:27017"),
                stringOption(options, "database", "mcpass"));
            case "central", "central_server" -> new MCPassCentralServer(
                stringOption(options, "url", "https://server.com"),
                stringOption(options, "token", ""),
                intOption(options, "timeout_seconds", 10));
            default -> throw new IllegalArgumentException("Unknown database.type: " + type);
        };
    }

    // --- RAM active-pass cache ---

    /**
     * Caches which pass is active for an identity.
     * @param identityUuid The owning identity UUID.
     * @param mcpassId The active pass code, or null to clear.
     */
    public static void cacheActivePass(UUID identityUuid, String mcpassId) {
        if (mcpassId == null) {
            ACTIVE_PASS_BY_IDENTITY.remove(identityUuid);
        } else {
            ACTIVE_PASS_BY_IDENTITY.put(identityUuid, mcpassId);
        }
    }

    /**
     * Reads the cached active pass code for an identity, if one is loaded.
     * @param identityUuid The owning identity UUID.
     * @return The cached active pass code, or empty when none is cached.
     */
    public static Optional<String> getCachedActivePass(UUID identityUuid) {
        return Optional.ofNullable(ACTIVE_PASS_BY_IDENTITY.get(identityUuid));
    }

    /**
     * Clears every cached active pass. Intended for shutdown and tests.
     */
    public static void clearCache() {
        ACTIVE_PASS_BY_IDENTITY.clear();
    }

    // --- Option helpers ---

    /**
     * Reads a string option, falling back to a default when absent.
     * @param options The option map.
     * @param key The option key.
     * @param fallback The default value.
     * @return The option value or the fallback.
     */
    private static String stringOption(Map<String, Object> options, String key, String fallback) {
        Object value = options == null ? null : options.get(key);
        return value == null ? fallback : value.toString();
    }

    /**
     * Reads an int option, falling back to a default when absent or unparseable.
     * @param options The option map.
     * @param key The option key.
     * @param fallback The default value.
     * @return The option value or the fallback.
     */
    private static int intOption(Map<String, Object> options, String key, int fallback) {
        Object value = options == null ? null : options.get(key);
        if (value instanceof Number number) {
            return number.intValue();
        }
        if (value != null) {
            try {
                return Integer.parseInt(value.toString());
            } catch (NumberFormatException ignored) {
                return fallback;
            }
        }
        return fallback;
    }
}
