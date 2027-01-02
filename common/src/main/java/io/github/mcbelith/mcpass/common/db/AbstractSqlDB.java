package io.github.mcbelith.mcpass.common.db;

import io.github.mcbelith.mcpass.api.db.IMCPassDB;
import io.github.mcbelith.mcpass.api.db.PassRewardStore;
import io.github.mcbelith.mcpass.api.model.MCPass;
import io.github.mcbelith.mcpass.api.model.MCPassDefinition;
import io.github.mcbelith.mcpass.common.model.SimpleMCPass;
import io.github.mcbelith.mcpass.common.model.SimpleMCPassDefinition;
import io.github.mcengine.mclibs.api.account.Account;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.logging.Logger;

/**
 * The pass queries the SQLite, MySQL and PostgreSQL backends share. A backend
 * supplies its {@link SqlDialect} and its connections.
 */
public abstract class AbstractSqlDB implements IMCPassDB {

    private static final Logger LOGGER = Logger.getLogger(AbstractSqlDB.class.getName());

    private static final String SELECT_PASS =
        "SELECT id, account_type, account_uuid, mcpass_id, is_active, points, time_end, level FROM mcpass_accounts ";
    private static final String SELECT_DEFINITION =
        "SELECT id, head_texture, currency, level_cost, max_level, name FROM mcpass_id ";

    /** The filter selecting one account's rows, bound by {@link #bindOwner}. */
    private static final String OWNER = "WHERE account_type = ? AND account_uuid = ?";
    private static final String OWNED_PASS = OWNER + " AND mcpass_id = ?";
    private static final String TOUCH = ", updated_at = CURRENT_TIMESTAMP ";
    private static final String CLEAR_ACTIVE =
        "UPDATE mcpass_accounts SET is_active = ?" + TOUCH + OWNER + " AND is_active = ?";

    /** One statement, so that two calls at once cannot leave two active passes. */
    private static final String SET_ACTIVE = "UPDATE mcpass_accounts SET is_active = (mcpass_id = ?)" + TOUCH + OWNER;

    private final SqlDialect dialect;
    private final SqlRunner sql;
    private final PassRewardStore rewards;

    /**
     * Creates the backend.
     * @param dialect The database's SQL.
     * @param driver The JDBC driver class; a missing one is logged, because the
     *               later "no suitable driver" failure does not name it.
     * @param connections Opens a connection for each call.
     * @param poolSize The number of worker threads.
     */
    AbstractSqlDB(SqlDialect dialect, String driver, SqlRunner.ConnectionSource connections, int poolSize) {
        this.dialect = dialect;
        this.sql = new SqlRunner(connections, poolSize, "MCPass-" + dialect);
        this.rewards = new SqlPassRewards(dialect, sql);
        try {
            Class.forName(driver);
        } catch (ClassNotFoundException e) {
            LOGGER.warning("JDBC driver " + driver
                + " is not on the classpath; database calls will fail until it is provided");
        }
    }

    @Override
    public CompletableFuture<Void> initializeSchema() {
        return sql.run("Failed to initialize the mcpass schema", connection -> {
            dialect.accounts().createTable(connection);
            for (String table : dialect.createTables()) {
                SqlRunner.update(connection, table, statement -> { });
            }
            return null;
        });
    }

    @Override
    public CompletableFuture<Void> createPass(Account account, String mcpassId) {
        return sql.run("Failed to create the pass", connection -> {
            dialect.accounts().ensure(connection, account);
            SqlRunner.update(connection, dialect.insertPass(), ps -> bindPass(ps, 1, account, mcpassId));
            return null;
        });
    }

    @Override
    public CompletableFuture<Optional<MCPass>> getPass(Account account, String mcpassId) {
        return sql.first("Failed to read the pass", SELECT_PASS + OWNED_PASS,
            ps -> bindPass(ps, 1, account, mcpassId), AbstractSqlDB::toPass);
    }

    @Override
    public CompletableFuture<Collection<MCPass>> getPasses(Account account) {
        return sql.list("Failed to read the passes", SELECT_PASS + OWNER + " ORDER BY id",
            ps -> bindOwner(ps, 1, account), AbstractSqlDB::toPass).thenApply(passes -> passes);
    }

    @Override
    public CompletableFuture<Optional<MCPass>> getActivePass(Account account) {
        return sql.first("Failed to read the active pass", SELECT_PASS + OWNER + " AND is_active = ?",
            ps -> ps.setBoolean(bindOwner(ps, 1, account), true), AbstractSqlDB::toPass);
    }

    @Override
    public CompletableFuture<Boolean> hasPass(Account account, String mcpassId) {
        return getPass(account, mcpassId).thenApply(Optional::isPresent);
    }

    @Override
    public CompletableFuture<Void> setActivePass(Account account, String mcpassId) {
        return update("Failed to set the active pass", SET_ACTIVE, ps -> {
            ps.setString(1, mcpassId);
            bindOwner(ps, 2, account);
        });
    }

    @Override
    public CompletableFuture<Void> clearActivePass(Account account) {
        return update("Failed to clear the active pass", CLEAR_ACTIVE, ps -> {
            ps.setBoolean(1, false);
            ps.setBoolean(bindOwner(ps, 2, account), true);
        });
    }

    @Override
    public CompletableFuture<Void> addPoints(Account account, String mcpassId, int amount) {
        // A long amount makes the database add in 64 bits, so the sum cannot overflow before it is capped.
        return updatePass("Failed to add the points", dialect.addPoints(), account, mcpassId, ps -> ps.setLong(1, amount));
    }

    @Override
    public CompletableFuture<Void> setPoints(Account account, String mcpassId, int points) {
        return updatePass("Failed to set the points", "points = ?", account, mcpassId,
            ps -> ps.setInt(1, Math.max(0, points)));
    }

    @Override
    public CompletableFuture<Void> setTimeEnd(Account account, String mcpassId, Instant timeEnd) {
        return updatePass("Failed to set the end of the pass", "time_end = ?", account, mcpassId,
            ps -> ps.setTimestamp(1, timeEnd == null ? null : Timestamp.from(timeEnd)));
    }

    @Override
    public CompletableFuture<Boolean> compareAndSetLevel(Account account, String mcpassId, int expected, int next) {
        return sql.update("Failed to change the pass level",
            "UPDATE mcpass_accounts SET level = ?" + TOUCH + OWNED_PASS + " AND level = ?", ps -> {
                ps.setInt(1, Math.max(0, next));
                ps.setInt(bindPass(ps, 2, account, mcpassId), expected);
            }).thenApply(rows -> rows == 1);
    }

    @Override
    public CompletableFuture<Void> savePassDefinition(String passId, String headTexture) {
        return sql.update("Failed to save the pass definition", dialect.upsertHeadTexture(), ps -> {
            ps.setString(1, passId);
            ps.setString(2, headTexture == null ? "" : headTexture);
        }).thenAccept(rows -> { });
    }

    @Override
    public CompletableFuture<Optional<MCPassDefinition>> getPassDefinition(String passId) {
        return sql.first("Failed to read the pass definition", SELECT_DEFINITION + "WHERE id = ?",
            ps -> ps.setString(1, passId), AbstractSqlDB::toDefinition);
    }

    @Override
    public CompletableFuture<Collection<MCPassDefinition>> getPassDefinitions() {
        return sql.list("Failed to read the pass definitions", SELECT_DEFINITION + "ORDER BY id",
            ps -> { }, AbstractSqlDB::toDefinition).thenApply(definitions -> definitions);
    }

    @Override
    public CompletableFuture<Void> renamePass(String passId, String name) {
        return update("Failed to rename the pass", "UPDATE mcpass_id SET name = ?" + TOUCH + "WHERE id = ?", ps -> {
            ps.setString(1, name);
            ps.setString(2, passId);
        });
    }

    @Override
    public CompletableFuture<Void> savePassItems(String passId, int page, String contentsBase64) {
        return sql.update("Failed to save the pass items", dialect.upsertItems(), ps -> {
            ps.setString(1, passId);
            ps.setInt(2, page);
            ps.setString(3, contentsBase64 == null ? "" : contentsBase64);
        }).thenAccept(rows -> { });
    }

    @Override
    public CompletableFuture<Optional<String>> getPassItems(String passId, int page) {
        return sql.first("Failed to read the pass items",
            "SELECT contents FROM mcpass_items WHERE pass_id = ? AND " + dialect.indexColumn() + " = ?", ps -> {
                ps.setString(1, passId);
                ps.setInt(2, page);
            }, rows -> rows.getString("contents"));
    }

    @Override
    public CompletableFuture<Integer> getPassItemPageCount(String passId) {
        // MAX of no rows is SQL NULL, which getInt reads as 0.
        return sql.first("Failed to count the item pages",
            "SELECT MAX(" + dialect.indexColumn() + ") FROM mcpass_items WHERE pass_id = ?",
            ps -> ps.setString(1, passId), rows -> rows.getInt(1)).thenApply(max -> max.orElse(0));
    }

    @Override
    public CompletableFuture<Void> savePassCurrency(String passId, String currency, long levelCost, int maxLevel) {
        return sql.update("Failed to save the pass currency",
            "UPDATE mcpass_id SET currency = ?, level_cost = ?, max_level = ?" + TOUCH + "WHERE id = ?", ps -> {
                ps.setString(1, currency == null ? "" : currency);
                ps.setLong(2, Math.max(0L, levelCost));
                ps.setInt(3, Math.max(0, maxLevel));
                ps.setString(4, passId);
            }).thenAccept(rows -> { });
    }

    @Override
    public PassRewardStore rewards() {
        return rewards;
    }

    @Override
    public void shutdown() {
        sql.shutdown();
    }

    /**
     * Updates one owned pass.
     * @param failure The message of the exception the future fails with.
     * @param assignment The {@code SET} assignment, with one parameter.
     * @param account The owning account.
     * @param mcpassId The pass definition code.
     * @param value Binds the assignment's parameter.
     * @return A future that completes when updated.
     */
    private CompletableFuture<Void> updatePass(String failure, String assignment, Account account, String mcpassId,
                                               SqlRunner.Binder value) {
        return update(failure, "UPDATE mcpass_accounts SET " + assignment + TOUCH + OWNED_PASS, ps -> {
            value.bind(ps);
            bindPass(ps, 2, account, mcpassId);
        });
    }

    private CompletableFuture<Void> update(String failure, String statement, SqlRunner.Binder binder) {
        return sql.update(failure, statement, binder).thenAccept(rows -> { });
    }

    /**
     * Binds the parameters of {@link #OWNED_PASS}.
     * @return The position of the next parameter.
     */
    private int bindPass(PreparedStatement ps, int index, Account account, String mcpassId) throws SQLException {
        int next = bindOwner(ps, index, account);
        ps.setString(next, mcpassId);
        return next + 1;
    }

    /**
     * Binds the parameters of {@link #OWNER}.
     * @return The position of the next parameter.
     */
    private int bindOwner(PreparedStatement ps, int index, Account account) throws SQLException {
        ps.setString(index, account.type());
        dialect.accounts().bindUuid(ps, index + 1, account);
        return index + 2;
    }

    private static MCPass toPass(ResultSet rows) throws SQLException {
        Timestamp end = rows.getTimestamp("time_end");
        return new SimpleMCPass(rows.getLong("id"),
            new Account(rows.getString("account_type"), UUID.fromString(rows.getString("account_uuid"))),
            rows.getString("mcpass_id"), rows.getBoolean("is_active"), rows.getInt("points"),
            end == null ? null : end.toInstant(), rows.getInt("level"));
    }

    private static MCPassDefinition toDefinition(ResultSet rows) throws SQLException {
        return new SimpleMCPassDefinition(rows.getString("id"), rows.getString("head_texture"),
            rows.getString("currency"), rows.getLong("level_cost"), rows.getInt("max_level"), rows.getString("name"));
    }
}
