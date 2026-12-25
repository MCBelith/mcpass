package io.github.mcbelith.mcpass.common.db;

import io.github.mcengine.mclibs.common.MCLibsProvider;

import java.sql.DriverManager;

/**
 * Stores passes on a MySQL or MariaDB server.
 */
public class MySQLDB extends AbstractSqlDB {

    /**
     * Creates the backend.
     * @param host The server host name or address.
     * @param port The server port, usually 3306.
     * @param database The database name.
     * @param username The database user.
     * @param password The database password.
     * @param verifyTls Whether to refuse a server without a valid certificate for the host.
     */
    public MySQLDB(String host, int port, String database, String username, String password,
                   boolean verifyTls) {
        super(SqlDialect.MYSQL, "com.mysql.cj.jdbc.Driver", () -> DriverManager.getConnection(
            MCLibsProvider.mysqlUrl(host, port, database, verifyTls)
                // Every game server writes and reads the end of a pass in the same time zone.
                + "&connectionTimeZone=UTC", username, password), 4);
    }
}
