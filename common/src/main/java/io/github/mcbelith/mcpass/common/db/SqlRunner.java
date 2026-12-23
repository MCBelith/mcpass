package io.github.mcbelith.mcpass.common.db;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.logging.Logger;

/**
 * Runs JDBC work off the game thread, each call on a short-lived connection of
 * its own. A failed call fails its future.
 */
final class SqlRunner {

    private static final Logger LOGGER = Logger.getLogger(SqlRunner.class.getName());
    private static final long SHUTDOWN_SECONDS = 10;

    private final ConnectionSource connections;
    private final ExecutorService executor;

    /**
     * Creates the runner with its own daemon threads.
     * @param connections Opens a connection for each call.
     * @param poolSize The number of worker threads.
     * @param poolName The base name of the worker threads.
     */
    SqlRunner(ConnectionSource connections, int poolSize, String poolName) {
        this.connections = connections;
        this.executor = Executors.newFixedThreadPool(poolSize,
            Thread.ofPlatform().daemon().name(poolName + "-", 1).factory());
    }

    /**
     * Runs work on a connection.
     * @param failure The message of the exception the future fails with.
     * @param work The work.
     * @param <T> The result type.
     * @return A future holding the result.
     */
    <T> CompletableFuture<T> run(String failure, SqlWork<T> work) {
        return CompletableFuture.supplyAsync(() -> {
            try (Connection connection = connections.open()) {
                return work.run(connection);
            } catch (SQLException e) {
                throw new IllegalStateException(failure, e);
            }
        }, executor);
    }

    /**
     * Runs work in a transaction, rolling it back when it fails.
     * @param failure The message of the exception the future fails with.
     * @param work The work.
     * @param <T> The result type.
     * @return A future holding the result.
     */
    <T> CompletableFuture<T> transaction(String failure, SqlWork<T> work) {
        return run(failure, connection -> {
            connection.setAutoCommit(false);
            try {
                T result = work.run(connection);
                connection.commit();
                return result;
            } catch (SQLException | RuntimeException e) {
                try {
                    connection.rollback();
                } catch (SQLException rollbackFailure) {
                    e.addSuppressed(rollbackFailure);
                }
                throw e;
            }
        });
    }

    /**
     * Runs one insert or update.
     * @param failure The message of the exception the future fails with.
     * @param sql The statement.
     * @param binder Sets its parameters.
     * @return A future holding the number of rows changed.
     */
    CompletableFuture<Integer> update(String failure, String sql, Binder binder) {
        return run(failure, connection -> update(connection, sql, binder));
    }

    /**
     * Runs one insert or update on an open connection.
     * @param connection The connection.
     * @param sql The statement.
     * @param binder Sets its parameters.
     * @return The number of rows changed.
     * @throws SQLException When the statement fails.
     */
    static int update(Connection connection, String sql, Binder binder) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            binder.bind(statement);
            return statement.executeUpdate();
        }
    }

    /**
     * Reads every row of a query.
     * @param failure The message of the exception the future fails with.
     * @param sql The query.
     * @param binder Sets its parameters.
     * @param mapper Turns the current row into a value.
     * @param <T> The value type.
     * @return A future holding the values.
     */
    <T> CompletableFuture<List<T>> list(String failure, String sql, Binder binder, RowMapper<T> mapper) {
        return run(failure, connection -> {
            try (PreparedStatement statement = connection.prepareStatement(sql)) {
                binder.bind(statement);
                List<T> values = new ArrayList<>();
                try (ResultSet rows = statement.executeQuery()) {
                    while (rows.next()) {
                        values.add(mapper.map(rows));
                    }
                }
                return values;
            }
        });
    }

    /**
     * Reads the first row of a query.
     * @param failure The message of the exception the future fails with.
     * @param sql The query.
     * @param binder Sets its parameters.
     * @param mapper Turns the row into a value; null reads as no row.
     * @param <T> The value type.
     * @return A future holding the value, empty when there is no row.
     */
    <T> CompletableFuture<Optional<T>> first(String failure, String sql, Binder binder, RowMapper<T> mapper) {
        return list(failure, sql, binder, mapper)
            .thenApply(values -> values.isEmpty() ? Optional.empty() : Optional.ofNullable(values.get(0)));
    }

    /**
     * Stops taking work and waits for the work already asked for.
     */
    void shutdown() {
        finish(executor);
    }

    /**
     * Stops a worker pool, waiting up to ten seconds for the work it holds.
     * @param executor The pool.
     */
    static void finish(ExecutorService executor) {
        executor.shutdown();
        try {
            if (!executor.awaitTermination(SHUTDOWN_SECONDS, TimeUnit.SECONDS)) {
                LOGGER.warning("Pass storage was closed with unfinished work");
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    /** Opens connections. */
    @FunctionalInterface
    interface ConnectionSource {
        /**
         * Opens a connection.
         * @return The connection; the runner closes it.
         * @throws SQLException When it cannot be opened.
         */
        Connection open() throws SQLException;
    }

    /**
     * Work on an open connection.
     * @param <T> The result type.
     */
    @FunctionalInterface
    interface SqlWork<T> {
        /**
         * Runs the work.
         * @param connection The connection.
         * @return The result.
         * @throws SQLException When a statement fails.
         */
        T run(Connection connection) throws SQLException;
    }

    /** Sets the parameters of a statement. */
    @FunctionalInterface
    interface Binder {
        /**
         * Sets the parameters.
         * @param statement The statement.
         * @throws SQLException When a value cannot be set.
         */
        void bind(PreparedStatement statement) throws SQLException;
    }

    /**
     * Reads a value from a row.
     * @param <T> The value type.
     */
    @FunctionalInterface
    interface RowMapper<T> {
        /**
         * Reads the current row.
         * @param rows The result set, on the row.
         * @return The value.
         * @throws SQLException When a column cannot be read.
         */
        T map(ResultSet rows) throws SQLException;
    }
}
