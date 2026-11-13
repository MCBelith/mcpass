package io.github.mcbelith.mcpass.common.db;

import io.github.mcbelith.mcpass.api.db.IMCPassDB;
import io.github.mcbelith.mcpass.api.model.Account;
import io.github.mcbelith.mcpass.api.model.MCPass;
import io.github.mcbelith.mcpass.api.model.MCPassDefinition;
import io.github.mcbelith.mcpass.common.model.SimpleMCPass;
import io.github.mcbelith.mcpass.common.model.SimpleMCPassDefinition;

import java.sql.Connection;
import java.sql.DatabaseMetaData;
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
import java.util.Locale;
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
     * The columns every pass read selects.
     */
    private static final String PASS_COLUMNS = "SELECT id, account_type, account_uuid, mcpass_id, is_active, points, time_end, level FROM mcpass_accounts ";

    /**
     * The filter selecting one account's rows; bound by {@link #bindOwner}.
     */
    private static final String OWNER = "account_type = ? AND account_uuid = ?";

    /**
     * The owner column rows carried before 0.6.0, when every pass belonged to an identity.
     */
    protected static final String LEGACY_IDENTITY_COLUMN = "identity_uuid";

    /**
     * The columns that arrived with pass levels in 0.8.0, added in place to
     * tables written by older versions: {table, column, portable definition}.
     * The same {@code ADD COLUMN} syntax works on SQLite, MySQL, and PostgreSQL.
     */
    private static final String[][] LEVEL_COLUMNS = {
        {"mcpass_accounts", "level", "INT NOT NULL DEFAULT 0"},
        {"mcpass_id", "currency", "VARCHAR(64) NOT NULL DEFAULT ''"},
        {"mcpass_id", "level_cost", "BIGINT NOT NULL DEFAULT 0"},
        {"mcpass_id", "max_level", "INT NOT NULL DEFAULT 0"},
    };

    /**
     * The columns every pass definition read selects.
     */
    private static final String DEFINITION_COLUMNS = "SELECT id, head_texture, currency, level_cost, max_level FROM mcpass_id ";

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
     * (account_type, account_uuid, mcpass_id) parameters.
     * @return The dialect-specific SQL.
     */
    protected abstract String insertPassIgnoreSql();

    /**
     * Supplies the "add points clamped to zero" update with
     * (amount, account_type, account_uuid, mcpass_id) parameters. The stored value must
     * never drop below zero.
     * @return The dialect-specific SQL.
     */
    protected abstract String addPointsSql();

    /**
     * Supplies the ordered statements that move a {@code mcpass_accounts} table
     * written before 0.6.0 — owner in {@code identity_uuid}, unique on
     * {@code (identity_uuid, mcpass_id)}, {@code account_uuid} nullable — to the
     * account key in place. Every row keeps its id and data; {@code account_uuid}
     * takes the identity UUID where it is empty, the old column and its unique
     * key are removed, and {@code (account_type, account_uuid, mcpass_id)}
     * becomes unique. They run only while the old column exists.
     * @return The dialect-specific migration statements.
     */
    protected abstract String[] legacyAccountMigration();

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
            if (hasColumn(conn, "mcpass_accounts", LEGACY_IDENTITY_COLUMN)) {
                migrateLegacyAccounts(conn);
            }
            for (String sql : schemaStatements()) {
                try (PreparedStatement ps = conn.prepareStatement(sql)) {
                    ps.executeUpdate();
                } catch (SQLException e) {
                    if (!isIgnorableSchemaError(e)) {
                        throw e;
                    }
                }
            }
            addLevelColumns(conn);
        }, "Failed to initialize the mcpass schema");
    }

    /** {@inheritDoc} */
    @Override
    public CompletableFuture<Void> createPass(Account account, String mcpassId) {
        return runAsyncOrThrow(conn -> {
            try (PreparedStatement ps = conn.prepareStatement(insertPassIgnoreSql())) {
                ps.setString(bindOwner(ps, 1, account), mcpassId);
                ps.executeUpdate();
            }
        }, "Failed to create pass");
    }

    /** {@inheritDoc} */
    @Override
    public CompletableFuture<Optional<MCPass>> getPass(Account account, String mcpassId) {
        return supplyAsync(Optional.empty(), conn -> {
            try (PreparedStatement ps = conn.prepareStatement(PASS_COLUMNS + "WHERE " + OWNER + " AND mcpass_id = ?")) {
                ps.setString(bindOwner(ps, 1, account), mcpassId);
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
    public CompletableFuture<Collection<MCPass>> getPasses(Account account) {
        return supplyAsync(Collections.emptyList(), conn -> {
            List<MCPass> passes = new ArrayList<>();
            try (PreparedStatement ps = conn.prepareStatement(PASS_COLUMNS + "WHERE " + OWNER + " ORDER BY id")) {
                bindOwner(ps, 1, account);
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
    public CompletableFuture<Optional<MCPass>> getActivePass(Account account) {
        return supplyAsync(Optional.empty(), conn -> {
            try (PreparedStatement ps = conn.prepareStatement(PASS_COLUMNS + "WHERE " + OWNER + " AND is_active = ?")) {
                ps.setBoolean(bindOwner(ps, 1, account), true);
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
    public CompletableFuture<Boolean> hasPass(Account account, String mcpassId) {
        return supplyAsync(Boolean.FALSE, conn -> {
            try (PreparedStatement ps = conn.prepareStatement("SELECT 1 FROM mcpass_accounts WHERE " + OWNER + " AND mcpass_id = ?")) {
                ps.setString(bindOwner(ps, 1, account), mcpassId);
                try (ResultSet rs = ps.executeQuery()) {
                    return rs.next();
                }
            }
        });
    }

    /** {@inheritDoc} */
    @Override
    public CompletableFuture<Void> setActivePass(Account account, String mcpassId) {
        // Deactivate every pass the account owns, then activate the target, in
        // one transaction so at most one pass is ever active.
        return runAsyncOrThrow(conn -> inTransaction(conn, () -> {
            String deactivate = "UPDATE mcpass_accounts SET is_active = ?, updated_at = CURRENT_TIMESTAMP WHERE " + OWNER + " AND is_active = ?";
            try (PreparedStatement ps = conn.prepareStatement(deactivate)) {
                ps.setBoolean(1, false);
                ps.setBoolean(bindOwner(ps, 2, account), true);
                ps.executeUpdate();
            }
            String activate = "UPDATE mcpass_accounts SET is_active = ?, updated_at = CURRENT_TIMESTAMP WHERE " + OWNER + " AND mcpass_id = ?";
            try (PreparedStatement ps = conn.prepareStatement(activate)) {
                ps.setBoolean(1, true);
                ps.setString(bindOwner(ps, 2, account), mcpassId);
                ps.executeUpdate();
            }
        }), "Failed to set the active pass");
    }

    /** {@inheritDoc} */
    @Override
    public CompletableFuture<Void> clearActivePass(Account account) {
        return runAsync(conn -> {
            String sql = "UPDATE mcpass_accounts SET is_active = ?, updated_at = CURRENT_TIMESTAMP WHERE " + OWNER + " AND is_active = ?";
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setBoolean(1, false);
                ps.setBoolean(bindOwner(ps, 2, account), true);
                ps.executeUpdate();
            }
        });
    }

    /** {@inheritDoc} */
    @Override
    public CompletableFuture<Void> addPoints(Account account, String mcpassId, int amount) {
        return runAsync(conn -> {
            try (PreparedStatement ps = conn.prepareStatement(addPointsSql())) {
                ps.setInt(1, amount);
                ps.setString(bindOwner(ps, 2, account), mcpassId);
                ps.executeUpdate();
            }
        });
    }

    /** {@inheritDoc} */
    @Override
    public CompletableFuture<Void> setPoints(Account account, String mcpassId, int points) {
        int clamped = Math.max(0, points);
        return runAsync(conn -> {
            String sql = "UPDATE mcpass_accounts SET points = ?, updated_at = CURRENT_TIMESTAMP WHERE " + OWNER + " AND mcpass_id = ?";
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setInt(1, clamped);
                ps.setString(bindOwner(ps, 2, account), mcpassId);
                ps.executeUpdate();
            }
        });
    }

    /** {@inheritDoc} */
    @Override
    public CompletableFuture<Void> setTimeEnd(Account account, String mcpassId, Instant timeEnd) {
        return runAsync(conn -> {
            String sql = "UPDATE mcpass_accounts SET time_end = ?, updated_at = CURRENT_TIMESTAMP WHERE " + OWNER + " AND mcpass_id = ?";
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                if (timeEnd == null) {
                    ps.setNull(1, java.sql.Types.TIMESTAMP);
                } else {
                    ps.setTimestamp(1, Timestamp.from(timeEnd));
                }
                ps.setString(bindOwner(ps, 2, account), mcpassId);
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
            String sql = DEFINITION_COLUMNS + "WHERE id = ?";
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
            String sql = DEFINITION_COLUMNS + "ORDER BY id";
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
    public CompletableFuture<Void> savePassCurrency(String passId, String currency, long levelCost, int maxLevel) {
        return runAsyncOrThrow(conn -> {
            String sql = "UPDATE mcpass_id SET currency = ?, level_cost = ?, max_level = ?, updated_at = CURRENT_TIMESTAMP WHERE id = ?";
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setString(1, currency == null ? "" : currency);
                ps.setLong(2, Math.max(0L, levelCost));
                ps.setInt(3, Math.max(0, maxLevel));
                ps.setString(4, passId);
                ps.executeUpdate();
            }
        }, "Failed to save the pass currency");
    }

    /** {@inheritDoc} */
    @Override
    public CompletableFuture<Boolean> compareAndSetLevel(Account account, String mcpassId, int expected, int next) {
        return CompletableFuture.supplyAsync(() -> {
            String sql = "UPDATE mcpass_accounts SET level = ?, updated_at = CURRENT_TIMESTAMP WHERE " + OWNER + " AND mcpass_id = ? AND level = ?";
            try (Connection conn = openConnection(); PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setInt(1, Math.max(0, next));
                int index = bindOwner(ps, 2, account);
                ps.setString(index, mcpassId);
                ps.setInt(index + 1, expected);
                return ps.executeUpdate() == 1;
            } catch (SQLException e) {
                throw new RuntimeException("Failed to change the pass level", e);
            }
        }, executor);
    }

    /** {@inheritDoc} */
    @Override
    public void shutdown() {
        executor.shutdown();
    }

    // --- Internal helpers ---

    /**
     * Binds an account's {@code account_type} and {@code account_uuid} to the
     * two parameters of {@link #OWNER}.
     * @param ps The statement.
     * @param index The position of {@code account_type}.
     * @param account The owning account.
     * @return The position of the next parameter.
     * @throws SQLException If a parameter cannot be set.
     */
    private static int bindOwner(PreparedStatement ps, int index, Account account) throws SQLException {
        ps.setString(index, account.type());
        ps.setString(index + 1, account.uuid().toString());
        return index + 2;
    }

    /**
     * Reports whether a table has a column, through the driver's metadata so no
     * dialect-specific catalog query is needed. Names are matched as stored and
     * in upper case, which covers every bundled dialect.
     * @param conn The open connection.
     * @param table The table name.
     * @param column The column name.
     * @return True when the column exists.
     * @throws SQLException If the metadata cannot be read.
     */
    static boolean hasColumn(Connection conn, String table, String column) throws SQLException {
        DatabaseMetaData meta = conn.getMetaData();
        for (String[] name : new String[][] {{table, column}, {table.toUpperCase(Locale.ROOT), column.toUpperCase(Locale.ROOT)}}) {
            try (ResultSet rs = meta.getColumns(conn.getCatalog(), conn.getSchema(), name[0], name[1])) {
                if (rs.next()) {
                    return true;
                }
            }
        }
        return false;
    }

    /**
     * Adds each of {@link #LEVEL_COLUMNS} that a table written before 0.8.0
     * lacks. Existing rows take the column default: level 0, and no currency.
     * @param conn The open connection.
     * @throws SQLException If a column cannot be added.
     */
    private static void addLevelColumns(Connection conn) throws SQLException {
        for (String[] column : LEVEL_COLUMNS) {
            if (!hasColumn(conn, column[0], column[1])) {
                try (PreparedStatement ps = conn.prepareStatement(
                        "ALTER TABLE " + column[0] + " ADD COLUMN " + column[1] + " " + column[2])) {
                    ps.executeUpdate();
                }
                LOGGER.info(() -> "Added " + column[0] + "." + column[1] + " for pass levels");
            }
        }
    }

    /**
     * Runs {@link #legacyAccountMigration()} in one transaction, so a failure
     * part way leaves the old table untouched where the dialect allows it
     * (SQLite and PostgreSQL; MySQL commits each DDL statement on its own).
     * @param conn The open connection.
     * @throws SQLException If a statement fails.
     */
    private void migrateLegacyAccounts(Connection conn) throws SQLException {
        inTransaction(conn, () -> {
            for (String sql : legacyAccountMigration()) {
                try (PreparedStatement ps = conn.prepareStatement(sql)) {
                    ps.executeUpdate();
                }
            }
        });
        LOGGER.info("Moved mcpass_accounts from identity_uuid to the account_type/account_uuid key");
    }

    /**
     * Runs work in a transaction, rolling back when it fails.
     * @param conn The open connection.
     * @param work The statements to run.
     * @throws SQLException If the work or the commit fails.
     */
    private static void inTransaction(Connection conn, SqlWork work) throws SQLException {
        boolean autoCommit = conn.getAutoCommit();
        conn.setAutoCommit(false);
        try {
            work.run();
            conn.commit();
        } catch (SQLException | RuntimeException e) {
            try {
                conn.rollback();
            } catch (SQLException rollbackEx) {
                e.addSuppressed(rollbackEx);
            }
            throw e;
        } finally {
            try {
                conn.setAutoCommit(autoCommit);
            } catch (SQLException ignored) {
                // The connection is closed right after; nothing to restore.
            }
        }
    }

    /**
     * Statements run inside {@link #inTransaction}.
     */
    @FunctionalInterface
    private interface SqlWork {
        /**
         * Runs the statements.
         * @throws SQLException If a statement fails.
         */
        void run() throws SQLException;
    }

    /**
     * Deserializes a mcpass row into the immutable pass view.
     * @param rs The result set positioned on a mcpass row.
     * @return The pass view.
     * @throws SQLException If a column cannot be read.
     */
    private static MCPass toPass(ResultSet rs) throws SQLException {
        long id = rs.getLong("id");
        Account account = new Account(rs.getString("account_type"), UUID.fromString(rs.getString("account_uuid")));
        String mcpassId = rs.getString("mcpass_id");
        boolean active = rs.getBoolean("is_active");
        int points = rs.getInt("points");
        Timestamp ts = rs.getTimestamp("time_end");
        Instant timeEnd = ts == null ? null : ts.toInstant();
        return new SimpleMCPass(id, account, mcpassId, active, points, timeEnd, rs.getInt("level"));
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
        return new SimpleMCPassDefinition(id, headTexture, rs.getString("currency"),
            rs.getLong("level_cost"), rs.getInt("max_level"));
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
