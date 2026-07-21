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
            "CREATE TABLE IF NOT EXISTS mcpass ("
                + "id INTEGER PRIMARY KEY AUTOINCREMENT, "
                + "identity_uuid VARCHAR(36) NOT NULL, "
                + "mcpass_id VARCHAR(255) NOT NULL, "
                + "is_active BOOLEAN NOT NULL DEFAULT 0, "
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
        return "INSERT OR IGNORE INTO mcpass (identity_uuid, mcpass_id) VALUES (?, ?)";
    }

    /** {@inheritDoc} */
    @Override
    protected String addPointsSql() {
        // max(0, points + ?) is SQLite's two-argument scalar max, clamping the
        // total so it never drops below zero.
        return "UPDATE mcpass SET points = max(0, points + ?), updated_at = CURRENT_TIMESTAMP "
             + "WHERE identity_uuid = ? AND mcpass_id = ?";
    }
}
