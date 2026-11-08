package io.github.mcbelith.mcpass.common.db;

import io.github.mcbelith.mcpass.api.model.Account;
import io.github.mcbelith.mcpass.api.model.MCPass;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Upgrades a SQLite file written before 0.6.0, when every pass was keyed by
 * {@code identity_uuid}, and checks the rows survive under the account key.
 */
class SQLiteLegacyMigrationTest {

    @TempDir
    Path tempDir;

    private SQLiteDB db;

    @AfterEach
    void tearDown() {
        if (db != null) {
            db.shutdown();
        }
    }

    @Test
    @DisplayName("Rows keyed by identity_uuid move to the identity account in place")
    void migratesLegacyRows() throws Exception {
        String file = tempDir.resolve("legacy.db").toString();
        UUID identity = UUID.randomUUID();
        UUID other = UUID.randomUUID();
        try (Connection conn = DriverManager.getConnection("jdbc:sqlite:" + file);
             Statement st = conn.createStatement()) {
            st.executeUpdate("CREATE TABLE mcpass_accounts ("
                + "id INTEGER PRIMARY KEY AUTOINCREMENT, "
                + "identity_uuid VARCHAR(36) NOT NULL, "
                + "mcpass_id VARCHAR(255) NOT NULL, "
                + "account_type VARCHAR(64) NOT NULL DEFAULT 'identity', "
                + "account_uuid VARCHAR(36), "
                + "is_active BOOLEAN NOT NULL DEFAULT 0, "
                + "points INT NOT NULL DEFAULT 0, "
                + "time_end TIMESTAMP NULL DEFAULT NULL, "
                + "created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP, "
                + "updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP, "
                + "UNIQUE (identity_uuid, mcpass_id))");
            insertLegacy(conn, identity, "season1", identity.toString(), true, 40);
            // A row from before account_uuid was filled in.
            insertLegacy(conn, other, "season2", null, false, 7);
        }

        db = new SQLiteDB(file);
        db.initializeSchema().join();

        MCPass migrated = db.getPass(Account.identity(identity), "season1").join().orElseThrow();
        assertEquals(1L, migrated.getId());
        assertTrue(migrated.isActive());
        assertEquals(40, migrated.getPoints());
        assertEquals(7, db.getPass(Account.identity(other), "season2").join().orElseThrow().getPoints());

        try (Connection conn = DriverManager.getConnection("jdbc:sqlite:" + file)) {
            assertFalse(AbstractSqlDB.hasColumn(conn, "mcpass_accounts", "identity_uuid"));
        }

        // New rows continue the id sequence and may use any account type.
        Account player = Account.player(identity);
        db.createPass(player, "season1").join();
        assertEquals(3L, db.getPass(player, "season1").join().orElseThrow().getId());

        // A second start finds nothing to migrate and keeps the data.
        db.initializeSchema().join();
        assertEquals(40, db.getPass(Account.identity(identity), "season1").join().orElseThrow().getPoints());
    }

    private static void insertLegacy(Connection conn, UUID identity, String passId, String accountUuid,
                                     boolean active, int points) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement("INSERT INTO mcpass_accounts "
            + "(identity_uuid, mcpass_id, account_uuid, is_active, points) VALUES (?, ?, ?, ?, ?)")) {
            ps.setString(1, identity.toString());
            ps.setString(2, passId);
            ps.setString(3, accountUuid);
            ps.setBoolean(4, active);
            ps.setInt(5, points);
            ps.executeUpdate();
        }
    }
}
