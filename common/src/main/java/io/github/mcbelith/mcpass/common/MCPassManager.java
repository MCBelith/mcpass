package io.github.mcbelith.mcpass.common;

import io.github.mcbelith.mcpass.api.db.IMCPassDB;
import io.github.mcbelith.mcpass.common.central.MCPassCentralServer;
import io.github.mcbelith.mcpass.common.db.MongoDB;
import io.github.mcbelith.mcpass.common.db.MySQLDB;
import io.github.mcbelith.mcpass.common.db.PostgreSQLDB;
import io.github.mcbelith.mcpass.common.db.SQLiteDB;

import java.util.Locale;
import java.util.Map;

/**
 * Builds the storage backend that {@code database.type} selects.
 */
public final class MCPassManager {

    private MCPassManager() {
    }

    /**
     * Builds the storage backend selected by {@code database.type}.
     * @param type The configured database type (sqlite, mysql, postgresql,
     *             mongodb, or central).
     * @param options The connection settings for the selected backend.
     * @return The constructed backend.
     * @throws IllegalArgumentException If the type is unknown, or the central
     *             server address or key is refused.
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
                stringOption(options, "password", ""),
                Boolean.parseBoolean(stringOption(options, "ssl", "false")));
            case "postgresql", "postgres" -> new PostgreSQLDB(
                stringOption(options, "host", "localhost"),
                intOption(options, "port", 5432),
                stringOption(options, "database", "mcpass"),
                stringOption(options, "username", "postgres"),
                stringOption(options, "password", ""),
                Boolean.parseBoolean(stringOption(options, "ssl", "false")));
            case "mongodb", "mongo" -> new MongoDB(
                stringOption(options, "uri", "mongodb://localhost:27017"),
                stringOption(options, "database", "mcpass"));
            case "central", "central_server" -> new MCPassCentralServer(
                stringOption(options, "url", "https://server.com"),
                stringOption(options, "token", ""),
                intOption(options, "timeout_seconds", 10));
            default -> throw new IllegalArgumentException("Unknown database.type: " + type
                + " (supported: sqlite, mysql, postgresql, mongodb, central)");
        };
    }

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
