package io.github.mcbelith.mcpass.common.db;

import io.github.mcbelith.mcpass.api.db.PassRewardStore;
import io.github.mcbelith.mcpass.api.model.PassSeason;
import io.github.mcbelith.mcpass.api.model.RewardSlot;
import io.github.mcengine.mclibs.api.account.Account;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.time.Instant;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.concurrent.CompletableFuture;

/** The rewards of passes in SQLite, MySQL and PostgreSQL. */
final class SqlPassRewards implements PassRewardStore {

    private static final String OF_PASS = " WHERE account_type = ? AND account_uuid = ? AND pass_id = ?";
    private static final String AT_SLOT = " AND page = ? AND slot = ?";

    /** Every table with rows of a pass, and the column that names it. The definition comes last, others refer to it. */
    private static final Map<String, String> TABLES = new LinkedHashMap<>();

    static {
        for (String table : new String[] {"mcpass_progress", "mcpass_rewards", "mcpass_costs", "mcpass_seasons",
            "mcpass_items"}) {
            TABLES.put(table, "pass_id");
        }
        TABLES.put("mcpass_accounts", "mcpass_id");
        TABLES.put("mcpass_id", "id");
    }

    private final SqlDialect dialect;
    private final SqlRunner sql;

    SqlPassRewards(SqlDialect dialect, SqlRunner sql) {
        this.dialect = dialect;
        this.sql = sql;
    }

    @Override
    public CompletableFuture<Void> initializeRewards() {
        return sql.run("Failed to initialize the tables of the pass rewards", connection -> {
            for (String table : dialect.createRewardTables()) {
                SqlRunner.update(connection, table, statement -> { });
            }
            return null;
        });
    }

    @Override
    public CompletableFuture<Void> saveSeason(String passId, PassSeason season) {
        return transaction("Failed to save the season of the pass", connection -> {
            SqlRunner.update(connection, "DELETE FROM mcpass_seasons WHERE pass_id = ?", ps -> ps.setString(1, passId));
            SqlRunner.update(connection, "INSERT INTO mcpass_seasons (pass_id, starts_at, ends_at, cost) VALUES (?, ?, ?, ?)",
                ps -> {
                    ps.setString(1, passId);
                    bind(ps, 2, season.starts());
                    bind(ps, 3, season.ends());
                    ps.setString(4, season.cost());
                });
        });
    }

    @Override
    public CompletableFuture<Optional<PassSeason>> getSeason(String passId) {
        return sql.first("Failed to read the season of the pass",
            "SELECT starts_at, ends_at, cost FROM mcpass_seasons WHERE pass_id = ?", ps -> ps.setString(1, passId),
            rows -> new PassSeason(instant(rows, "starts_at"), instant(rows, "ends_at"), rows.getString("cost")));
    }

    @Override
    public CompletableFuture<Void> saveCost(String passId, RewardSlot slot, String cost) {
        return transaction("Failed to save the cost of the reward", connection -> {
            SqlRunner.update(connection, "DELETE FROM mcpass_costs WHERE pass_id = ?" + AT_SLOT, ps -> {
                ps.setString(1, passId);
                bind(ps, 2, slot);
            });
            if (cost != null) {
                SqlRunner.update(connection, "INSERT INTO mcpass_costs (pass_id, page, slot, cost) VALUES (?, ?, ?, ?)",
                    ps -> {
                        ps.setString(1, passId);
                        bind(ps, 2, slot);
                        ps.setString(4, cost);
                    });
            }
        });
    }

    @Override
    public CompletableFuture<Map<RewardSlot, String>> getCosts(String passId) {
        return sql.list("Failed to read the costs of the pass", "SELECT page, slot, cost FROM mcpass_costs WHERE pass_id = ?",
            ps -> ps.setString(1, passId), rows -> Map.entry(slot(rows), rows.getString("cost"))).thenApply(SqlPassRewards::sorted);
    }

    @Override
    public CompletableFuture<Boolean> claimReward(Account account, String passId, RewardSlot slot) {
        return sql.update("Failed to unlock the reward", dialect.insertReward(), ps -> {
            int next = bind(ps, account, passId);
            bind(ps, next, slot);
            ps.setLong(next + 2, System.currentTimeMillis());
        }).thenApply(rows -> rows == 1);
    }

    @Override
    public CompletableFuture<Void> releaseReward(Account account, String passId, RewardSlot slot) {
        return sql.update("Failed to lock the reward again", "DELETE FROM mcpass_rewards" + OF_PASS + AT_SLOT,
            ps -> bind(ps, bind(ps, account, passId), slot)).thenAccept(rows -> { });
    }

    @Override
    public CompletableFuture<Boolean> collectReward(Account account, String passId, RewardSlot slot, boolean collected) {
        // The values stand in the statement, because they are no input.
        return sql.update("Failed to mark the reward", "UPDATE mcpass_rewards SET is_collected = " + collected + OF_PASS
            + AT_SLOT + " AND is_collected = " + !collected, ps -> bind(ps, bind(ps, account, passId), slot))
            .thenApply(rows -> rows == 1);
    }

    @Override
    public CompletableFuture<Map<RewardSlot, Boolean>> getRewards(Account account, String passId) {
        return sql.list("Failed to read the unlocked rewards", "SELECT page, slot, is_collected FROM mcpass_rewards" + OF_PASS,
            ps -> bind(ps, account, passId), rows -> Map.entry(slot(rows), rows.getBoolean("is_collected")))
            .thenApply(SqlPassRewards::sorted);
    }

    @Override
    public CompletableFuture<Boolean> takePoints(Account account, String passId, int points) {
        return sql.update("Failed to take the points", "UPDATE mcpass_accounts SET points = points - ?, "
            + "updated_at = CURRENT_TIMESTAMP WHERE account_type = ? AND account_uuid = ? AND mcpass_id = ? AND points >= ?",
            ps -> {
                ps.setInt(1, points);
                ps.setString(2, account.type());
                dialect.accounts().bindUuid(ps, 3, account);
                ps.setString(4, passId);
                ps.setInt(5, points);
            }).thenApply(rows -> rows == 1);
    }

    @Override
    public CompletableFuture<Void> addProgress(Account account, String passId, Map<String, Long> amounts) {
        return transaction("Failed to save the progress", connection -> {
            for (Map.Entry<String, Long> done : amounts.entrySet()) {
                SqlRunner.update(connection, dialect.addProgress(), ps -> {
                    int next = bind(ps, account, passId);
                    ps.setString(next, done.getKey());
                    ps.setLong(next + 1, done.getValue());
                });
            }
        });
    }

    @Override
    public CompletableFuture<Map<String, Long>> getProgress(Account account, String passId) {
        return sql.list("Failed to read the progress", "SELECT task, amount FROM mcpass_progress" + OF_PASS,
            ps -> bind(ps, account, passId), rows -> Map.entry(rows.getString("task"), rows.getLong("amount")))
            .thenApply(rows -> {
                Map<String, Long> progress = new HashMap<>();
                rows.forEach(row -> progress.put(row.getKey(), row.getValue()));
                return progress;
            });
    }

    @Override
    public CompletableFuture<Void> deletePass(String passId) {
        return transaction("Failed to delete the pass", connection -> {
            for (Map.Entry<String, String> table : TABLES.entrySet()) {
                SqlRunner.update(connection, "DELETE FROM " + table.getKey() + " WHERE " + table.getValue() + " = ?",
                    ps -> ps.setString(1, passId));
            }
        });
    }

    /** Work that is stored as a whole or not at all. */
    private interface Change {
        void run(Connection connection) throws SQLException;
    }

    private CompletableFuture<Void> transaction(String failure, Change change) {
        return sql.run(failure, connection -> {
            connection.setAutoCommit(false);
            try {
                change.run(connection);
                connection.commit();
            } catch (SQLException | RuntimeException e) {
                connection.rollback();
                throw e;
            }
            return null;
        });
    }

    /** Binds the parameters of {@link #OF_PASS} and returns the next position. */
    private int bind(PreparedStatement ps, Account account, String passId) throws SQLException {
        ps.setString(1, account.type());
        dialect.accounts().bindUuid(ps, 2, account);
        ps.setString(3, passId);
        return 4;
    }

    private static void bind(PreparedStatement ps, int index, RewardSlot slot) throws SQLException {
        ps.setInt(index, slot.page());
        ps.setInt(index + 1, slot.number());
    }

    private static void bind(PreparedStatement ps, int index, Instant at) throws SQLException {
        if (at == null) {
            ps.setNull(index, Types.BIGINT);
        } else {
            ps.setLong(index, at.toEpochMilli());
        }
    }

    private static Instant instant(ResultSet rows, String column) throws SQLException {
        long millis = rows.getLong(column);
        return rows.wasNull() ? null : Instant.ofEpochMilli(millis);
    }

    private static RewardSlot slot(ResultSet rows) throws SQLException {
        return new RewardSlot(rows.getInt("page"), rows.getInt("slot"));
    }

    private static <T> Map<RewardSlot, T> sorted(Iterable<Map.Entry<RewardSlot, T>> rows) {
        Map<RewardSlot, T> values = new TreeMap<>();
        rows.forEach(row -> values.put(row.getKey(), row.getValue()));
        return values;
    }
}
