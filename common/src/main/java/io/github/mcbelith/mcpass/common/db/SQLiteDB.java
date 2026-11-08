package io.github.mcbelith.mcpass.common.db;

import io.github.mcbelith.mcpass.api.db.IMCPassDB;

import java.sql.Connection;
import java.sql.SQLException;

/**
 * SQLite implementation of {@link IMCPassDB}.
 *
 * <p>Stores every pass in a single local database file, which makes it the
 * zero-configuration default backend. A single worker thread serializes all
 * access so file writes never contend. The schema matches the MCPass central
 * server's SQLite schema, so a database file can be moved between the two.</p>
 */
public class SQLiteDB extends AbstractSqlDB {

    /**
     * JDBC URL pointing at the database file.
     */
    private final String jdbcUrl;

    /**
     * Creates a SQLite backend for the given database file.
     * @param dbPath The file path of the SQLite database.
     */
    public SQLiteDB(String dbPath) {
        super(1, "MCPass-SQLite");
        this.jdbcUrl = "jdbc:sqlite:" + dbPath;
        loadDriver("org.sqlite.JDBC");
    }

    /** {@inheritDoc} */
    @Override
    protected Connection openConnection() throws SQLException {
        return connect(jdbcUrl);
    }

    /** {@inheritDoc} */
    @Override
    protected String[] schemaStatements() {
        return new String[] {
            accountsTable("mcpass_accounts", true),
            "CREATE TABLE IF NOT EXISTS mcpass_id ("
                + "id VARCHAR(255) PRIMARY KEY, "
                + "head_texture TEXT NOT NULL, "
                + "created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP, "
                + "updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP)",
            "CREATE TABLE IF NOT EXISTS mcpass_items ("
                + "pass_id VARCHAR(255) NOT NULL, "
                + "\"index\" INT NOT NULL DEFAULT 1, "
                + "contents TEXT, "
                + "created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP, "
                + "updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP, "
                + "UNIQUE (pass_id, \"index\"), "
                + "FOREIGN KEY (pass_id) REFERENCES mcpass_id(id))"
        };
    }

    /** {@inheritDoc} */
    /**
     * Builds the {@code mcpass_accounts} DDL, keyed by the account.
     * @param table The table name to create.
     * @param ifNotExists Whether to add {@code IF NOT EXISTS}.
     * @return The CREATE TABLE statement.
     */
    private static String accountsTable(String table, boolean ifNotExists) {
        return "CREATE TABLE " + (ifNotExists ? "IF NOT EXISTS " : "") + table + " ("
            + "id INTEGER PRIMARY KEY AUTOINCREMENT, "
            + "account_type VARCHAR(64) NOT NULL, "
            + "account_uuid VARCHAR(36) NOT NULL, "
            + "mcpass_id VARCHAR(255) NOT NULL, "
            + "is_active BOOLEAN NOT NULL DEFAULT 0, "
            + "points INT NOT NULL DEFAULT 0, "
            + "time_end TIMESTAMP NULL DEFAULT NULL, "
            + "created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP, "
            + "updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP, "
            + "UNIQUE (account_type, account_uuid, mcpass_id))";
    }

    /**
     * {@inheritDoc}
     *
     * <p>SQLite cannot drop a column that a UNIQUE constraint names, so the
     * table is rebuilt: the rows are copied, ids included, into a table of the
     * new shape, which then replaces the old one. {@code AUTOINCREMENT} keeps
     * counting from the highest copied id.</p>
     */
    @Override
    protected String[] legacyAccountMigration() {
        return new String[] {
            "DROP TABLE IF EXISTS mcpass_accounts_migrating",
            accountsTable("mcpass_accounts_migrating", false),
            "INSERT INTO mcpass_accounts_migrating "
                + "(id, account_type, account_uuid, mcpass_id, is_active, points, time_end, created_at, updated_at) "
                + "SELECT id, COALESCE(account_type, 'identity'), COALESCE(account_uuid, identity_uuid), "
                + "mcpass_id, is_active, points, time_end, created_at, updated_at FROM mcpass_accounts",
            "DROP TABLE mcpass_accounts",
            "ALTER TABLE mcpass_accounts_migrating RENAME TO mcpass_accounts"
        };
    }

    @Override
    protected String insertPassIgnoreSql() {
        return "INSERT OR IGNORE INTO mcpass_accounts (account_type, account_uuid, mcpass_id) "
             + "VALUES (?, ?, ?)";
    }

    /** {@inheritDoc} */
    @Override
    protected String addPointsSql() {
        // max(0, points + ?) is SQLite's two-argument scalar max, clamping the
        // total so it never drops below zero.
        return "UPDATE mcpass_accounts SET points = max(0, points + ?), updated_at = CURRENT_TIMESTAMP "
             + "WHERE account_type = ? AND account_uuid = ? AND mcpass_id = ?";
    }

    /** {@inheritDoc} */
    @Override
    protected String upsertPassDefinitionSql() {
        return "INSERT INTO mcpass_id (id, head_texture) VALUES (?, ?) "
             + "ON CONFLICT(id) DO UPDATE SET head_texture = excluded.head_texture, updated_at = CURRENT_TIMESTAMP";
    }

    /** {@inheritDoc} */
    @Override
    protected String upsertPassItemsSql() {
        return "INSERT INTO mcpass_items (pass_id, \"index\", contents) VALUES (?, ?, ?) "
             + "ON CONFLICT(pass_id, \"index\") DO UPDATE SET contents = excluded.contents, updated_at = CURRENT_TIMESTAMP";
    }
}
