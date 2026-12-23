package io.github.mcbelith.mcpass.common.db;

import io.github.mcengine.mclibs.api.account.Account;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Runs {@link SQLiteDB} against a real file to prove it creates the shared
 * {@code accounts} table, keys {@code mcpass_accounts} to it, and inserts the
 * account before a pass is first written.
 */
class SQLiteSharedAccountsTest {

    @TempDir
    Path tempDir;

    private SQLiteDB db;

    @BeforeEach
    void openDatabase() {
        db = new SQLiteDB(file());
        db.initializeSchema().join();
    }

    @AfterEach
    void closeDatabase() {
        db.shutdown();
    }

    @Test
    void createsTheSharedAccountsTableAndNoAccountProperty() throws SQLException {
        Set<String> tables = new HashSet<>();
        try (Connection conn = connect(); Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery("SELECT name FROM sqlite_master WHERE type = 'table'")) {
            while (rs.next()) {
                tables.add(rs.getString("name"));
            }
        }
        assertTrue(tables.contains("accounts"), tables.toString());
        assertTrue(tables.contains("mcpass_accounts"), tables.toString());
        assertFalse(tables.contains("account_property"), tables.toString());
    }

    @Test
    void passesReferenceAccounts() throws SQLException {
        Set<String> referenced = new HashSet<>();
        try (Connection conn = connect(); Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery("PRAGMA foreign_key_list(mcpass_accounts)")) {
            while (rs.next()) {
                referenced.add(rs.getString("table") + "." + rs.getString("from") + "->" + rs.getString("to"));
            }
        }
        assertTrue(referenced.contains("accounts.account_type->account_type"), referenced.toString());
        assertTrue(referenced.contains("accounts.account_uuid->account_uuid"), referenced.toString());
    }

    @Test
    void createsTheAccountBeforeThePass() throws SQLException {
        Account owner = Account.player(UUID.randomUUID());
        db.createPass(owner, "season1").join();
        db.createPass(owner, "season2").join();

        assertEquals(1, countAccounts(owner));
        assertTrue(db.hasPass(owner, "season2").join());
    }

    @Test
    void refusesAPassWithoutItsAccount() throws SQLException {
        try (Connection conn = connect(); Statement stmt = conn.createStatement()) {
            stmt.execute("PRAGMA foreign_keys = ON");
            assertThrows(SQLException.class, () -> stmt.executeUpdate(
                "INSERT INTO mcpass_accounts (account_type, account_uuid, mcpass_id) VALUES ('player', '"
                    + UUID.randomUUID() + "', 'season1')"));
        }
    }

    private int countAccounts(Account account) throws SQLException {
        try (Connection conn = connect();
             PreparedStatement ps = conn.prepareStatement("SELECT COUNT(*) FROM accounts WHERE account_type = ? AND account_uuid = ?")) {
            ps.setString(1, account.type());
            ps.setString(2, account.uuid().toString());
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                return rs.getInt(1);
            }
        }
    }

    private String file() {
        return tempDir.resolve("shared.db").toString();
    }

    private Connection connect() throws SQLException {
        return DriverManager.getConnection("jdbc:sqlite:" + file());
    }
}
