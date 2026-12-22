package io.github.mcbelith.mcpass.common.db;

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
     */
    public MySQLDB(String host, int port, String database, String username, String password) {
        super(SqlDialect.MYSQL, "com.mysql.cj.jdbc.Driver", () -> DriverManager.getConnection(
            "jdbc:mysql://" + host + ":" + port + "/" + database, username, password), 4);
    }
}
