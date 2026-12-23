package io.github.mcbelith.mcpass.common.db;

import java.sql.DriverManager;

/**
 * Stores passes in one local SQLite file, the default backend. A single worker
 * thread runs every call, so file writes never contend, and every connection
 * enforces foreign keys.
 */
public class SQLiteDB extends AbstractSqlDB {

    /**
     * Creates the backend.
     * @param dbPath The path of the database file.
     */
    public SQLiteDB(String dbPath) {
        super(SqlDialect.SQLITE, "org.sqlite.JDBC",
            () -> DriverManager.getConnection("jdbc:sqlite:" + dbPath + "?foreign_keys=true"), 1);
    }
}
