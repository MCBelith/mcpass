package io.github.mcbelith.mcpass.common.db;

import java.sql.DriverManager;

/**
 * Stores passes on a PostgreSQL server.
 */
public class PostgreSQLDB extends AbstractSqlDB {

    /**
     * Creates the backend.
     * @param host The server host name or address.
     * @param port The server port, usually 5432.
     * @param database The database name.
     * @param username The database user.
     * @param password The database password.
     */
    public PostgreSQLDB(String host, int port, String database, String username, String password) {
        super(SqlDialect.POSTGRESQL, "org.postgresql.Driver", () -> DriverManager.getConnection(
            "jdbc:postgresql://" + host + ":" + port + "/" + database, username, password), 4);
    }
}
