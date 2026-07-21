package io.github.mcbelith.mcpass.common.db;

import io.github.mcbelith.mcpass.api.db.IMCPassDB;
import io.github.mcbelith.mcpass.api.model.MCPass;
import io.github.mcbelith.mcpass.api.model.MCPassDefinition;
import io.github.mcbelith.mcpass.common.model.SimpleMCPass;
import io.github.mcbelith.mcpass.common.model.SimpleMCPassDefinition;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Base class for JDBC-backed {@link IMCPassDB} implementations.
 *
 * <p>All query logic shared by the SQLite, MySQL, and PostgreSQL backends lives
 * here; concrete subclasses only supply their connection and the few
 * dialect-specific statements (schema DDL, insert-ignore, and the clamped
 * point add). Every operation runs asynchronously on a dedicated daemon
 * executor and opens a short-lived connection through {@link #openConnection()},
 * so no external connection pool is required and the game thread is never
 * blocked.</p>
 *
 * <p>Failure semantics mirror the central server client: reads resolve to their
 * neutral fallback (empty optional, empty collection, or {@code false}) and
 * writes complete normally after logging, while {@link #createPass},
 * {@link #setActivePass}, and {@link #initializeSchema} complete exceptionally
 * so callers can react.</p>
 */
public abstract class AbstractSqlDB implements IMCPassDB {

    /**
     * Logger for connection and statement failures.
     */
    private static final Logger LOGGER = Logger.getLogger(AbstractSqlDB.class.getName());

    /**
     * The account type stored for passes owned through MCIdentity. The
     * {@code mcpass_accounts.account_type} column lets the schema also describe
     * other account kinds (world, guild, clan), but this plugin always binds
     * ownership to an identity, so it always writes {@code "identity"}.
     */
    protected static final String IDENTITY_ACCOUNT_TYPE = "identity";

    /**
     * Dedicated executor running every database operation off the game thread.
     */
    private final ExecutorService executor;

    /**
     * Creates the backend with its own asynchronous executor.
     * @param poolSize The number of worker threads. SQLite must use 1 so file
     *                 writes never contend; client-server databases may use more.
     * @param poolName The base name given to the worker threads.
     */
    protected AbstractSqlDB(int poolSize, String poolName) {
        AtomicInteger counter = new AtomicInteger(1);
        this.executor = Executors.newFixedThreadPool(poolSize, runnable -> {
            Thread thread = new Thread(runnable, poolName + "-" + counter.getAndIncrement());
            thread.setDaemon(true);
            return thread;
        });
    }

    /**
     * Opens a new connection to the database.
     * @return The open connection; the caller closes it after the operation.
     * @throws SQLException If the connection cannot be established.
     */
    protected abstract Connection openConnection() throws SQLException;

    /**
     * Registers a JDBC driver class, logging a warning when it is missing so
     * misconfigured servers get an actionable message instead of a later
     * "no suitable driver" failure.
     * @param driverClassName The fully qualified driver class name.
     */
    protected static void loadDriver(String driverClassName) {
        try {
            Class.forName(driverClassName);
        } catch (ClassNotFoundException e) {
            LOGGER.warning("JDBC driver " + driverClassName + " is not on the classpath; database calls will fail until it is provided");
        }
    }

    // --- Dialect hooks ---

    /**
     * Supplies the ordered DDL statements creating the schema.
     * @return The dialect-specific schema statements.
     */
    protected abstract String[] schemaStatements();

    /**
     * Decides whether a schema statement failure may be ignored, e.g. a
     * "type already exists" error on re-run.
     * @param e The schema failure.
     * @return true when initialization should continue past the failure.
     */
    protected boolean isIgnorableSchemaError(SQLException e) {
        return false;
    }

    /**
     * Supplies the insert-if-absent statement for a pass with
     * (identity_uuid, mcpass_id, account_type, account_uuid) parameters.
     * @return The dialect-specific SQL.
     */
    protected abstract String insertPassIgnoreSql();

    /**
     * Supplies the "add points clamped to zero" update with
     * (amount, identity_uuid, mcpass_id) parameters. The stored value must
     * never drop below zero.
     * @return The dialect-specific SQL.
     */
    protected abstract String addPointsSql();

    /**
     * Supplies the upsert statement for a pass definition with
     * (id, head_texture) parameters, replacing the head texture of an existing
     * row.
     * @return The dialect-specific SQL.
     */
    protected abstract String upsertPassDefinitionSql();

    /**
     * Supplies the upsert statement for one editor item page with
     * (pass_id, index, contents) parameters, replacing the contents of an
     * existing (pass_id, index) row.
     * @return The dialect-specific SQL.
     */
    protected abstract String upsertPassItemsSql();

    /**
     * Supplies the properly quoted name of the {@code index} page column, which
     * is a reserved word in several SQL dialects. Defaults to the double-quoted
     * form used by SQLite and PostgreSQL.
     * @return The quoted column reference.
     */
    protected String indexColumn() {
        return "\"index\"";
    }

    // --- IMCPassDB ---

    /** {@inheritDoc} */
    @Override
    public CompletableFuture<Void> initializeSchema() {
        return runAsyncOrThrow(conn -> {
            for (String sql : schemaStatements()) {
                try (PreparedStatement ps = conn.prepareStatement(sql)) {
                    ps.executeUpdate();
                } catch (SQLException e) {
                    if (!isIgnorableSchemaError(e)) {
                        throw e;
                    }
                }
            }
        }, "Failed to initialize the mcpass schema");
    }

    /** {@inheritDoc} */
    @Override
    public CompletableFuture<Void> createPass(UUID identityUuid, String mcpassId) {
        return runAsyncOrThrow(conn -> {
            try (PreparedStatement ps = conn.prepareStatement(insertPassIgnoreSql())) {
                ps.setString(1, identityUuid.toString());
                ps.setString(2, mcpassId);
                // The account is an identity, so the generalized account columns
                // mirror the identity binding: type "identity", uuid = identity.
                ps.setString(3, IDENTITY_ACCOUNT_TYPE);
                ps.setString(4, identityUuid.toString());
                ps.executeUpdate();
            }
        }, "Failed to create pass");
    }

    /** {@inheritDoc} */
    @Override
    public CompletableFuture<Optional<MCPass>> getPass(UUID identityUuid, String mcpassId) {
        return supplyAsync(Optional.empty(), conn -> {
            String sql = "SELECT id, identity_uuid, mcpass_id, is_active, points, time_end FROM mcpass_accounts WHERE identity_uuid = ? AND mcpass_id = ?";
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setString(1, identityUuid.toString());
                ps.setString(2, mcpassId);
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) {
                        return Optional.of(toPass(rs));
                    }
                }
            }
            return Optional.empty();
        });
    }

    /** {@inheritDoc} */
    @Override
    public CompletableFuture<Collection<MCPass>> getPasses(UUID identityUuid) {
        return supplyAsync(Collections.emptyList(), conn -> {
            List<MCPass> passes = new ArrayList<>();
            String sql = "SELECT id, identity_uuid, mcpass_id, is_active, points, time_end FROM mcpass_accounts WHERE identity_uuid = ? ORDER BY id";
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setString(1, identityUuid.toString());
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        passes.add(toPass(rs));
                    }
                }
            }
            return passes;
        });
    }

    /** {@inheritDoc} */
    @Override
    public CompletableFuture<Optional<MCPass>> getActivePass(UUID identityUuid) {
        return supplyAsync(Optional.empty(), conn -> {
            String sql = "SELECT id, identity_uuid, mcpass_id, is_active, points, time_end FROM mcpass_accounts WHERE identity_uuid = ? AND is_active = ?";
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setString(1, identityUuid.toString());
                ps.setBoolean(2, true);
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) {
                        return Optional.of(toPass(rs));
                    }
                }
            }
            return Optional.empty();
        });
    }

    /** {@inheritDoc} */
    @Override
    public CompletableFuture<Boolean> hasPass(UUID identityUuid, String mcpassId) {
        return supplyAsync(Boolean.FALSE, conn -> {
            String sql = "SELECT 1 FROM mcpass_accounts WHERE identity_uuid = ? AND mcpass_id = ?";
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setString(1, identityUuid.toString());
                ps.setString(2, mcpassId);
                try (ResultSet rs = ps.executeQuery()) {
                    return rs.next();
                }
            }
        });
    }

    /** {@inheritDoc} */
    @Override
    public CompletableFuture<Void> setActivePass(UUID identityUuid, String mcpassId) {
        // Deactivate every pass the identity owns, then activate the target, in
        // one transaction so at most one pass is ever active.
        return runAsyncOrThrow(conn -> {
            try {
                conn.setAutoCommit(false);
                String deactivate = "UPDATE mcpass_accounts SET is_active = ?, updated_at = CURRENT_TIMESTAMP WHERE identity_uuid = ? AND is_active = ?";
                try (PreparedStatement ps = conn.prepareStatement(deactivate)) {
                    ps.setBoolean(1, false);
                    ps.setString(2, identityUuid.toString());
                    ps.setBoolean(3, true);
                    ps.executeUpdate();
                }
                String activate = "UPDATE mcpass_accounts SET is_active = ?, updated_at = CURRENT_TIMESTAMP WHERE identity_uuid = ? AND mcpass_id = ?";
                try (PreparedStatement ps = conn.prepareStatement(activate)) {
                    ps.setBoolean(1, true);
                    ps.setString(2, identityUuid.toString());
                    ps.setString(3, mcpassId);
                    ps.executeUpdate();
                }
                conn.commit();
            } catch (SQLException e) {
                try {
                    conn.rollback();
                } catch (SQLException rollbackEx) {
                    e.addSuppressed(rollbackEx);
                }
                throw e;
            } finally {
                try {
                    conn.setAutoCommit(true);
                } catch (SQLException ignored) {
                }
            }
        }, "Failed to set the active pass");
    }

    /** {@inheritDoc} */
    @Override
    public CompletableFuture<Void> clearActivePass(UUID identityUuid) {
        return runAsync(conn -> {
            String sql = "UPDATE mcpass_accounts SET is_active = ?, updated_at = CURRENT_TIMESTAMP WHERE identity_uuid = ? AND is_active = ?";
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setBoolean(1, false);
                ps.setString(2, identityUuid.toString());
                ps.setBoolean(3, true);
                ps.executeUpdate();
            }
        });
    }

    /** {@inheritDoc} */
    @Override
    public CompletableFuture<Void> addPoints(UUID identityUuid, String mcpassId, int amount) {
        return runAsync(conn -> {
            try (PreparedStatement ps = conn.prepareStatement(addPointsSql())) {
                ps.setInt(1, amount);
                ps.setString(2, identityUuid.toString());
                ps.setString(3, mcpassId);
                ps.executeUpdate();
            }
        });
    }

    /** {@inheritDoc} */
    @Override
    public CompletableFuture<Void> setPoints(UUID identityUuid, String mcpassId, int points) {
        int clamped = Math.max(0, points);
        return runAsync(conn -> {
            String sql = "UPDATE mcpass_accounts SET points = ?, updated_at = CURRENT_TIMESTAMP WHERE identity_uuid = ? AND mcpass_id = ?";
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setInt(1, clamped);
                ps.setString(2, identityUuid.toString());
                ps.setString(3, mcpassId);
                ps.executeUpdate();
            }
        });
    }

    /** {@inheritDoc} */
    @Override
    public CompletableFuture<Void> setTimeEnd(UUID identityUuid, String mcpassId, Instant timeEnd) {
        return runAsync(conn -> {
            String sql = "UPDATE mcpass_accounts SET time_end = ?, updated_at = CURRENT_TIMESTAMP WHERE identity_uuid = ? AND mcpass_id = ?";
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                if (timeEnd == null) {
                    ps.setNull(1, java.sql.Types.TIMESTAMP);
                } else {
                    ps.setTimestamp(1, Timestamp.from(timeEnd));
                }
                ps.setString(2, identityUuid.toString());
                ps.setString(3, mcpassId);
                ps.executeUpdate();
            }
        });
    }

    // --- Pass definitions and editor item pages ---

    /** {@inheritDoc} */
    @Override
    public CompletableFuture<Void> savePassDefinition(String passId, String headTexture) {
        String texture = headTexture == null ? "" : headTexture;
        return runAsyncOrThrow(conn -> {
            try (PreparedStatement ps = conn.prepareStatement(upsertPassDefinitionSql())) {
                ps.setString(1, passId);
                ps.setString(2, texture);
                ps.executeUpdate();
            }
        }, "Failed to save the pass definition");
    }

    /** {@inheritDoc} */
    @Override
    public CompletableFuture<Optional<MCPassDefinition>> getPassDefinition(String passId) {
        return supplyAsync(Optional.empty(), conn -> {
            String sql = "SELECT id, head_texture FROM mcpass_id WHERE id = ?";
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setString(1, passId);
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) {
                        return Optional.of(toDefinition(rs));
                    }
                }
            }
            return Optional.empty();
        });
    }

    /** {@inheritDoc} */
    @Override
    public CompletableFuture<Collection<MCPassDefinition>> getPassDefinitions() {
        return supplyAsync(Collections.emptyList(), conn -> {
            List<MCPassDefinition> definitions = new ArrayList<>();
            String sql = "SELECT id, head_texture FROM mcpass_id ORDER BY id";
            try (PreparedStatement ps = conn.prepareStatement(sql);
                 ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    definitions.add(toDefinition(rs));
                }
            }
            return definitions;
        });
    }

    /** {@inheritDoc} */
    @Override
    public CompletableFuture<Void> savePassItems(String passId, int page, String contentsBase64) {
        String contents = contentsBase64 == null ? "" : contentsBase64;
        return runAsyncOrThrow(conn -> {
            try (PreparedStatement ps = conn.prepareStatement(upsertPassItemsSql())) {
                ps.setString(1, passId);
                ps.setInt(2, page);
                ps.setString(3, contents);
                ps.executeUpdate();
            }
        }, "Failed to save the pass items");
    }

    /** {@inheritDoc} */
    @Override
    public CompletableFuture<Optional<String>> getPassItems(String passId, int page) {
        return supplyAsync(Optional.empty(), conn -> {
            String sql = "SELECT contents FROM mcpass_items WHERE pass_id = ? AND " + indexColumn() + " = ?";
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setString(1, passId);
                ps.setInt(2, page);
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) {
                        return Optional.ofNullable(rs.getString("contents"));
                    }
                }
            }
            return Optional.empty();
        });
    }

    /** {@inheritDoc} */
    @Override
    public CompletableFuture<Integer> getPassItemPageCount(String passId) {
        return supplyAsync(0, conn -> {
            String sql = "SELECT MAX(" + indexColumn() + ") FROM mcpass_items WHERE pass_id = ?";
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setString(1, passId);
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) {
                        int max = rs.getInt(1);
                        return rs.wasNull() ? 0 : max;
                    }
                }
            }
            return 0;
        });
    }

    /** {@inheritDoc} */
    @Override
    public void shutdown() {
        executor.shutdown();
    }

    // --- Internal helpers ---

    /**
     * Deserializes a mcpass row into the immutable pass view.
     * @param rs The result set positioned on a mcpass row.
     * @return The pass view.
     * @throws SQLException If a column cannot be read.
     */
    private static MCPass toPass(ResultSet rs) throws SQLException {
        long id = rs.getLong("id");
        UUID identityUuid = UUID.fromString(rs.getString("identity_uuid"));
        String mcpassId = rs.getString("mcpass_id");
        boolean active = rs.getBoolean("is_active");
        int points = rs.getInt("points");
        Timestamp ts = rs.getTimestamp("time_end");
        Instant timeEnd = ts == null ? null : ts.toInstant();
        return new SimpleMCPass(id, identityUuid, mcpassId, active, points, timeEnd);
    }

    /**
     * Deserializes a mcpass_id row into the immutable pass definition view.
     * @param rs The result set positioned on a mcpass_id row.
     * @return The definition view.
     * @throws SQLException If a column cannot be read.
     */
    private static MCPassDefinition toDefinition(ResultSet rs) throws SQLException {
        String id = rs.getString("id");
        String headTexture = rs.getString("head_texture");
        return new SimpleMCPassDefinition(id, headTexture);
    }

    /**
     * Runs a connection-scoped write asynchronously, logging any SQL failure
     * without failing the returned future.
     * @param action The action to run with an open connection.
     * @return A future that completes once the write finishes.
     */
    protected CompletableFuture<Void> runAsync(SqlConsumer action) {
        return CompletableFuture.runAsync(() -> {
            try (Connection conn = openConnection()) {
                action.accept(conn);
            } catch (SQLException e) {
                LOGGER.log(Level.WARNING, "Database write failed", e);
            }
        }, executor);
    }

    /**
     * Runs a connection-scoped write asynchronously, wrapping any SQL failure
     * in an unchecked exception so the returned future completes exceptionally.
     * @param action The action to run with an open connection.
     * @param failureMessage The message for the wrapping exception.
     * @return A future that completes once the write finishes.
     */
    protected CompletableFuture<Void> runAsyncOrThrow(SqlConsumer action, String failureMessage) {
        return CompletableFuture.runAsync(() -> {
            try (Connection conn = openConnection()) {
                action.accept(conn);
            } catch (SQLException e) {
                throw new RuntimeException(failureMessage, e);
            }
        }, executor);
    }

    /**
     * Supplies a connection-scoped read asynchronously, returning a fallback
     * on failure.
     * @param fallback The value to return if the read fails.
     * @param action The action that produces the result from an open connection.
     * @param <T> The result type.
     * @return A future that completes with the result, or the fallback on failure.
     */
    @SuppressWarnings("unchecked")
    protected <T> CompletableFuture<T> supplyAsync(Object fallback, SqlFunction<T> action) {
        return CompletableFuture.supplyAsync(() -> {
            try (Connection conn = openConnection()) {
                return action.apply(conn);
            } catch (SQLException e) {
                LOGGER.log(Level.WARNING, "Database read failed", e);
                return (T) fallback;
            }
        }, executor);
    }

    /**
     * A connection-scoped action that may throw {@link SQLException}.
     */
    @FunctionalInterface
    protected interface SqlConsumer {
        /**
         * Runs the action against an open connection.
         * @param conn The open connection.
         * @throws SQLException If the action fails.
         */
        void accept(Connection conn) throws SQLException;
    }

    /**
     * A connection-scoped function that may throw {@link SQLException}.
     * @param <T> The result type.
     */
    @FunctionalInterface
    protected interface SqlFunction<T> {
        /**
         * Produces a result from an open connection.
         * @param conn The open connection.
         * @return The result.
         * @throws SQLException If the action fails.
         */
        T apply(Connection conn) throws SQLException;
    }

    /**
     * Opens a connection through {@link DriverManager}.
     * @param jdbcUrl The JDBC URL.
     * @return The open connection.
     * @throws SQLException If the connection cannot be established.
     */
    protected static Connection connect(String jdbcUrl) throws SQLException {
        return DriverManager.getConnection(jdbcUrl);
    }

    /**
     * Opens an authenticated connection through {@link DriverManager}.
     * @param jdbcUrl The JDBC URL.
     * @param username The database user.
     * @param password The database password.
     * @return The open connection.
     * @throws SQLException If the connection cannot be established.
     */
    protected static Connection connect(String jdbcUrl, String username, String password) throws SQLException {
        return DriverManager.getConnection(jdbcUrl, username, password);
    }
}
