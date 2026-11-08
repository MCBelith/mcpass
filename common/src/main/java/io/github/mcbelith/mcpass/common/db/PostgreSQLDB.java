package io.github.mcbelith.mcpass.common.db;

import io.github.mcbelith.mcpass.api.db.IMCPassDB;

import java.sql.Connection;
import java.sql.SQLException;

/**
 * PostgreSQL implementation of {@link IMCPassDB}.
 *
 * <p>Connects to a PostgreSQL server, using a {@code BIGSERIAL} primary key and
 * {@code ON CONFLICT DO NOTHING} for idempotent pass ownership. PostgreSQL has
 * no {@code ON UPDATE CURRENT_TIMESTAMP} clause, so {@code updated_at} is
 * refreshed explicitly by every update statement.</p>
 */
public class PostgreSQLDB extends AbstractSqlDB {

    /**
     * JDBC URL pointing at the PostgreSQL database.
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
     * Creates a PostgreSQL backend for the given server and credentials.
     * @param host The server host name or address.
     * @param port The server port, usually 5432.
     * @param database The database name.
     * @param username The database user.
     * @param password The database password.
     */
    public PostgreSQLDB(String host, int port, String database, String username, String password) {
        super(4, "MCPass-PostgreSQL");
        this.jdbcUrl = String.format("jdbc:postgresql://%s:%d/%s", host, port, database);
        this.username = username;
        this.password = password;
        loadDriver("org.postgresql.Driver");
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
                + "id BIGSERIAL PRIMARY KEY, "
                + "account_type VARCHAR(64) NOT NULL, "
                + "account_uuid VARCHAR(36) NOT NULL, "
                + "mcpass_id VARCHAR(255) NOT NULL, "
                + "is_active BOOLEAN NOT NULL DEFAULT FALSE, "
                + "points INT NOT NULL DEFAULT 0, "
                + "time_end TIMESTAMP NULL DEFAULT NULL, "
                + "created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP, "
                + "updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP, "
                + "CONSTRAINT uq_mcpass_accounts_account UNIQUE (account_type, account_uuid, mcpass_id))",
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

    /**
     * {@inheritDoc}
     *
     * <p>Runs in one transaction. Dropping {@code identity_uuid} also drops the
     * unique constraint that named it.</p>
     */
    @Override
    protected String[] legacyAccountMigration() {
        return new String[] {
            "UPDATE mcpass_accounts SET account_uuid = identity_uuid WHERE account_uuid IS NULL",
            "ALTER TABLE mcpass_accounts ALTER COLUMN account_type DROP DEFAULT",
            "ALTER TABLE mcpass_accounts ALTER COLUMN account_uuid SET NOT NULL",
            "ALTER TABLE mcpass_accounts DROP COLUMN identity_uuid",
            "ALTER TABLE mcpass_accounts ADD CONSTRAINT uq_mcpass_accounts_account "
                + "UNIQUE (account_type, account_uuid, mcpass_id)"
        };
    }

    /** {@inheritDoc} */
    @Override
    protected String insertPassIgnoreSql() {
        return "INSERT INTO mcpass_accounts (account_type, account_uuid, mcpass_id) "
             + "VALUES (?, ?, ?) ON CONFLICT (account_type, account_uuid, mcpass_id) DO NOTHING";
    }

    /** {@inheritDoc} */
    @Override
    protected String addPointsSql() {
        return "UPDATE mcpass_accounts SET points = GREATEST(0, points + ?), updated_at = CURRENT_TIMESTAMP "
             + "WHERE account_type = ? AND account_uuid = ? AND mcpass_id = ?";
    }

    /** {@inheritDoc} */
    @Override
    protected String upsertPassDefinitionSql() {
        return "INSERT INTO mcpass_id (id, head_texture) VALUES (?, ?) "
             + "ON CONFLICT (id) DO UPDATE SET head_texture = EXCLUDED.head_texture, updated_at = CURRENT_TIMESTAMP";
    }

    /** {@inheritDoc} */
    @Override
    protected String upsertPassItemsSql() {
        return "INSERT INTO mcpass_items (pass_id, \"index\", contents) VALUES (?, ?, ?) "
             + "ON CONFLICT (pass_id, \"index\") DO UPDATE SET contents = EXCLUDED.contents, updated_at = CURRENT_TIMESTAMP";
    }
}
