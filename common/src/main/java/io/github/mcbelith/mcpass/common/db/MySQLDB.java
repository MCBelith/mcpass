package io.github.mcbelith.mcpass.common.db;

import io.github.mcbelith.mcpass.api.db.IMCPassDB;

import java.sql.Connection;
import java.sql.SQLException;

/**
 * MySQL (and MariaDB) implementation of {@link IMCPassDB}.
 *
 * <p>Connects to a MySQL-compatible server, which suits networks that already
 * run one for other plugins. Ownership inserts use {@code INSERT IGNORE} and
 * the schema uses the requested {@code AUTO_INCREMENT} primary key with the
 * native {@code ON UPDATE CURRENT_TIMESTAMP} clause on {@code updated_at}.</p>
 */
public class MySQLDB extends AbstractSqlDB {

    /**
     * JDBC URL pointing at the MySQL database.
     */
    private final String jdbcUrl;

    /**
     * Database user.
     */
    private final String username;

    /**
     * Database password.
     */
    private final String password;

    /**
     * Creates a MySQL backend for the given server and credentials.
     * @param host The server host name or address.
     * @param port The server port, usually 3306.
     * @param database The database name.
     * @param username The database user.
     * @param password The database password.
     */
    public MySQLDB(String host, int port, String database, String username, String password) {
        super(4, "MCPass-MySQL");
        this.jdbcUrl = String.format("jdbc:mysql://%s:%d/%s", host, port, database);
        this.username = username;
        this.password = password;
        loadDriver("com.mysql.cj.jdbc.Driver");
    }

    /** {@inheritDoc} */
    @Override
    protected Connection openConnection() throws SQLException {
        return connect(jdbcUrl, username, password);
    }

    /** {@inheritDoc} */
    @Override
    protected String[] schemaStatements() {
        return new String[] {
            "CREATE TABLE IF NOT EXISTS mcpass_accounts ("
                + "id BIGINT AUTO_INCREMENT PRIMARY KEY, "
                + "account_type VARCHAR(64) NOT NULL, "
                + "account_uuid VARCHAR(36) NOT NULL, "
                + "mcpass_id VARCHAR(255) NOT NULL, "
                + "is_active BOOLEAN NOT NULL DEFAULT FALSE, "
                + "points INT NOT NULL DEFAULT 0, "
                + "time_end TIMESTAMP NULL DEFAULT NULL, "
                + "created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP, "
                + "updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP, "
                + "UNIQUE KEY uq_mcpass_accounts_account (account_type, account_uuid, mcpass_id))",
            "CREATE TABLE IF NOT EXISTS mcpass_id ("
                + "id VARCHAR(255) PRIMARY KEY, "
                + "head_texture TEXT NOT NULL, "
                + "created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP, "
                + "updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP)",
            "CREATE TABLE IF NOT EXISTS mcpass_items ("
                + "pass_id VARCHAR(255) NOT NULL, "
                + "`index` INT NOT NULL DEFAULT 1, "
                + "contents TEXT, "
                + "created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP, "
                + "updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP, "
                + "UNIQUE KEY uq_mcpass_items_page (pass_id, `index`), "
                + "FOREIGN KEY (pass_id) REFERENCES mcpass_id(id))"
        };
    }

    /**
     * {@inheritDoc}
     *
     * <p>MySQL commits each DDL statement on its own, so the steps are written
     * to be safe to repeat: the old column is what triggers the migration, and
     * it is dropped together with its unique key and the new key's creation in
     * one final, atomic {@code ALTER TABLE}.</p>
     */
    @Override
    protected String[] legacyAccountMigration() {
        return new String[] {
            "UPDATE mcpass_accounts SET account_uuid = identity_uuid WHERE account_uuid IS NULL",
            "ALTER TABLE mcpass_accounts MODIFY account_type VARCHAR(64) NOT NULL, MODIFY account_uuid VARCHAR(36) NOT NULL",
            "ALTER TABLE mcpass_accounts DROP INDEX uq_mcpass_identity, DROP COLUMN identity_uuid, "
                + "ADD UNIQUE KEY uq_mcpass_accounts_account (account_type, account_uuid, mcpass_id)"
        };
    }

    /** {@inheritDoc} */
    @Override
    protected String insertPassIgnoreSql() {
        return "INSERT IGNORE INTO mcpass_accounts (account_type, account_uuid, mcpass_id) "
             + "VALUES (?, ?, ?)";
    }

    /** {@inheritDoc} */
    @Override
    protected String addPointsSql() {
        return "UPDATE mcpass_accounts SET points = GREATEST(0, points + ?), updated_at = CURRENT_TIMESTAMP "
             + "WHERE account_type = ? AND account_uuid = ? AND mcpass_id = ?";
    }

    /** {@inheritDoc} */
    @Override
    protected String indexColumn() {
        // MySQL treats INDEX as a reserved word and quotes identifiers with
        // backticks rather than the double quotes SQLite and PostgreSQL use.
        return "`index`";
    }

    /** {@inheritDoc} */
    @Override
    protected String upsertPassDefinitionSql() {
        return "INSERT INTO mcpass_id (id, head_texture) VALUES (?, ?) "
             + "ON DUPLICATE KEY UPDATE head_texture = VALUES(head_texture), updated_at = CURRENT_TIMESTAMP";
    }

    /** {@inheritDoc} */
    @Override
    protected String upsertPassItemsSql() {
        return "INSERT INTO mcpass_items (pass_id, `index`, contents) VALUES (?, ?, ?) "
             + "ON DUPLICATE KEY UPDATE contents = VALUES(contents), updated_at = CURRENT_TIMESTAMP";
    }
}
