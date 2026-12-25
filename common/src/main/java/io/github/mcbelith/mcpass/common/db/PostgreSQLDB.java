package io.github.mcbelith.mcpass.common.db;

import io.github.mcengine.mclibs.common.MCLibsProvider;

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
     * @param verifyTls Whether to refuse a server without a valid certificate for the host.
     */
    public PostgreSQLDB(String host, int port, String database, String username, String password,
                        boolean verifyTls) {
        super(SqlDialect.POSTGRESQL, "org.postgresql.Driver", () -> DriverManager.getConnection(
            MCLibsProvider.postgresqlUrl(host, port, database, verifyTls), username, password), 4);
    }
}
