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
            "CREATE TABLE IF NOT EXISTS mcpass ("
                + "id BIGINT AUTO_INCREMENT PRIMARY KEY, "
                + "identity_uuid VARCHAR(36) NOT NULL, "
                + "mcpass_id VARCHAR(255) NOT NULL, "
                + "is_active BOOLEAN NOT NULL DEFAULT FALSE, "
                + "points INT NOT NULL DEFAULT 0, "
                + "time_end TIMESTAMP NULL DEFAULT NULL, "
                + "created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP, "
                + "updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP, "
                + "UNIQUE KEY uq_mcpass_identity (identity_uuid, mcpass_id))"
        };
    }

    /** {@inheritDoc} */
    @Override
    protected String insertPassIgnoreSql() {
        return "INSERT IGNORE INTO mcpass (identity_uuid, mcpass_id) VALUES (?, ?)";
    }

    /** {@inheritDoc} */
    @Override
    protected String addPointsSql() {
        return "UPDATE mcpass SET points = GREATEST(0, points + ?), updated_at = CURRENT_TIMESTAMP "
             + "WHERE identity_uuid = ? AND mcpass_id = ?";
    }
}
