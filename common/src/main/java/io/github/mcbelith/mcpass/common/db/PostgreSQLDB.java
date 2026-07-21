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
            "CREATE TABLE IF NOT EXISTS mcpass ("
                + "id BIGSERIAL PRIMARY KEY, "
                + "identity_uuid VARCHAR(36) NOT NULL, "
                + "mcpass_id VARCHAR(255) NOT NULL, "
                + "is_active BOOLEAN NOT NULL DEFAULT FALSE, "
                + "points INT NOT NULL DEFAULT 0, "
                + "time_end TIMESTAMP NULL DEFAULT NULL, "
                + "created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP, "
                + "updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP, "
                + "UNIQUE (identity_uuid, mcpass_id))"
        };
    }

    /** {@inheritDoc} */
    @Override
    protected String insertPassIgnoreSql() {
        return "INSERT INTO mcpass (identity_uuid, mcpass_id) VALUES (?, ?) ON CONFLICT (identity_uuid, mcpass_id) DO NOTHING";
    }

    /** {@inheritDoc} */
    @Override
    protected String addPointsSql() {
        return "UPDATE mcpass SET points = GREATEST(0, points + ?), updated_at = CURRENT_TIMESTAMP "
             + "WHERE identity_uuid = ? AND mcpass_id = ?";
    }
}
