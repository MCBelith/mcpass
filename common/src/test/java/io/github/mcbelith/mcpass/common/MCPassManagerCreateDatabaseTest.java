package io.github.mcbelith.mcpass.common;

import io.github.mcbelith.mcpass.api.db.IMCPassDB;
import io.github.mcbelith.mcpass.common.central.MCPassCentralServer;
import io.github.mcbelith.mcpass.common.db.MySQLDB;
import io.github.mcbelith.mcpass.common.db.PostgreSQLDB;
import io.github.mcbelith.mcpass.common.db.SQLiteDB;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * Verifies the {@code database.type} backend factory selects the right
 * {@link IMCPassDB} implementation and rejects unknown types.
 */
class MCPassManagerCreateDatabaseTest {

    @Test
    @DisplayName("Known types map to their backend, with aliases")
    void knownTypes() {
        assertInstanceOf(SQLiteDB.class, MCPassManager.createDatabase("sqlite", Map.of("file", "x.db")));
        assertInstanceOf(MySQLDB.class, MCPassManager.createDatabase("mysql", Map.of()));
        assertInstanceOf(MySQLDB.class, MCPassManager.createDatabase("mariadb", Map.of()));
        assertInstanceOf(PostgreSQLDB.class, MCPassManager.createDatabase("postgresql", Map.of()));
        assertInstanceOf(PostgreSQLDB.class, MCPassManager.createDatabase("postgres", Map.of()));
        assertInstanceOf(MCPassCentralServer.class,
            MCPassManager.createDatabase("central", Map.of("url", "https://example.com", "token", "t")));
    }

    @Test
    @DisplayName("Type matching is case-insensitive and trimmed")
    void normalization() {
        assertInstanceOf(SQLiteDB.class, MCPassManager.createDatabase("  SQLite  ", Map.of("file", "x.db")));
    }

    @Test
    @DisplayName("Unknown types are rejected")
    void unknownType() {
        assertThrows(IllegalArgumentException.class, () -> MCPassManager.createDatabase("redis", Map.of()));
    }

    @Test
    @DisplayName("A central server is not reached over plain http")
    void plainHttp() {
        assertThrows(IllegalArgumentException.class, () ->
            MCPassManager.createDatabase("central", Map.of("url", "http://example.com", "token", "t")));
    }
}
