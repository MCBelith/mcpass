/**
 * Data access for the MCPass system. Hosts the selectable storage backends:
 * {@code SQLiteDB} (the default), {@code MySQLDB}, {@code PostgreSQLDB}, and
 * {@code MongoDB}, plus the {@code central} package for the MCPass central REST
 * server. The relational backends share their query logic through
 * {@code AbstractSqlDB}.
 */
package io.github.mcbelith.mcpass.common.db;
