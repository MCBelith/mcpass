package io.github.mcbelith.mcpass.common.db;

import io.github.mcengine.mclibs.common.sql.SharedAccounts;

import java.util.List;

/**
 * The SQL that differs between the databases MCPass stores passes in.
 */
enum SqlDialect {
    /** SQLite. */
    SQLITE(SharedAccounts.SQLITE, "INTEGER PRIMARY KEY AUTOINCREMENT", "\"index\"", "max", "min",
        "TIMESTAMP", ""),
    /** MySQL and MariaDB. */
    MYSQL(SharedAccounts.MYSQL, "BIGINT AUTO_INCREMENT PRIMARY KEY", "`index`", "GREATEST", "LEAST",
        "TIMESTAMP", " ON UPDATE CURRENT_TIMESTAMP"),
    /** PostgreSQL. */
    POSTGRESQL(SharedAccounts.POSTGRESQL, "BIGSERIAL PRIMARY KEY", "\"index\"", "GREATEST", "LEAST",
        "TIMESTAMPTZ", "");

    private final SharedAccounts accounts;
    private final String idColumn;
    private final String indexColumn;
    private final String greatest;
    private final String least;
    private final String instantType;
    private final String updatedAtSuffix;

    /**
     * @param accounts The shared {@code accounts} table in this dialect.
     * @param idColumn The definition of a generated numeric primary key.
     * @param indexColumn The quoted name of the {@code index} column, a reserved word.
     * @param greatest The function returning the greater of two numbers.
     * @param least The function returning the lesser of two numbers.
     * @param instantType The type of a column that holds a moment, the same one in every time zone.
     * @param updatedAtSuffix What {@code updated_at} columns end with.
     */
    SqlDialect(SharedAccounts accounts, String idColumn, String indexColumn, String greatest, String least,
               String instantType, String updatedAtSuffix) {
        this.accounts = accounts;
        this.idColumn = idColumn;
        this.indexColumn = indexColumn;
        this.greatest = greatest;
        this.least = least;
        this.instantType = instantType;
        this.updatedAtSuffix = updatedAtSuffix;
    }

    /** {@return the shared {@code accounts} table} */
    SharedAccounts accounts() {
        return accounts;
    }

    /** {@return the quoted name of the page number column} */
    String indexColumn() {
        return indexColumn;
    }

    /** {@return the statements that create the MCPass tables, in order} */
    List<String> createTables() {
        String timestamps = "created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP, "
            + "updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP" + updatedAtSuffix;
        return List.of(
            "CREATE TABLE IF NOT EXISTS mcpass_accounts ("
                + "id " + idColumn + ", "
                + "account_type " + accounts.typeColumn() + " NOT NULL, "
                + "account_uuid " + accounts.uuidColumn() + " NOT NULL, "
                + "mcpass_id VARCHAR(255) NOT NULL, "
                + "is_active BOOLEAN NOT NULL DEFAULT FALSE, "
                + "points INT NOT NULL DEFAULT 0, "
                + "level INT NOT NULL DEFAULT 0, "
                + "time_end " + instantType + " NULL DEFAULT NULL, "
                + timestamps + ", "
                + SharedAccounts.FOREIGN_KEY + " ON DELETE CASCADE, "
                + "CONSTRAINT uq_mcpass_accounts_account UNIQUE (account_type, account_uuid, mcpass_id))",
            "CREATE TABLE IF NOT EXISTS mcpass_id ("
                + "id VARCHAR(255) PRIMARY KEY, "
                + "head_texture TEXT NOT NULL, "
                + "currency VARCHAR(64) NOT NULL DEFAULT '', "
                + "level_cost BIGINT NOT NULL DEFAULT 0, "
                + "max_level INT NOT NULL DEFAULT 0, "
                + "name VARCHAR(64) NOT NULL DEFAULT '', "
                + timestamps + ")",
            "CREATE TABLE IF NOT EXISTS mcpass_items ("
                + "pass_id VARCHAR(255) NOT NULL, "
                + indexColumn + " INT NOT NULL DEFAULT 1, "
                + "contents TEXT, "
                + timestamps + ", "
                + "CONSTRAINT uq_mcpass_items_page UNIQUE (pass_id, " + indexColumn + "), "
                + "FOREIGN KEY (pass_id) REFERENCES mcpass_id(id))");
    }

    /** {@return the statements that create the tables of {@link SqlPassRewards}, in order} */
    List<String> createRewardTables() {
        String owner = "account_type " + accounts.typeColumn() + " NOT NULL, "
            + "account_uuid " + accounts.uuidColumn() + " NOT NULL, ";
        String pass = "pass_id VARCHAR(255) NOT NULL, ";
        String place = "page INT NOT NULL, slot INT NOT NULL, ";
        String ownerKey = SharedAccounts.FOREIGN_KEY + " ON DELETE CASCADE, PRIMARY KEY (account_type, account_uuid, pass_id, ";
        return List.of(
            "CREATE TABLE IF NOT EXISTS mcpass_seasons (pass_id VARCHAR(255) PRIMARY KEY, "
                + "starts_at BIGINT NULL, ends_at BIGINT NULL, cost TEXT NOT NULL)",
            "CREATE TABLE IF NOT EXISTS mcpass_costs (" + pass + place + "cost TEXT NOT NULL, "
                + "PRIMARY KEY (pass_id, page, slot))",
            "CREATE TABLE IF NOT EXISTS mcpass_rewards (" + owner + pass + place
                + "is_collected BOOLEAN NOT NULL DEFAULT FALSE, unlocked_at BIGINT NOT NULL, " + ownerKey + "page, slot))",
            "CREATE TABLE IF NOT EXISTS mcpass_progress (" + owner + pass
                + "task VARCHAR(128) NOT NULL, amount BIGINT NOT NULL, " + ownerKey + "task))");
    }

    /** {@return the insert of an unlocked reward, which changes no row when it is there} */
    String insertReward() {
        String insert = " INTO mcpass_rewards (account_type, account_uuid, pass_id, page, slot, unlocked_at) "
            + "VALUES (?, ?, ?, ?, ?, ?)";
        return this == MYSQL ? "INSERT IGNORE" + insert
            : "INSERT" + insert + " ON CONFLICT (account_type, account_uuid, pass_id, page, slot) DO NOTHING";
    }

    /** {@return the insert of progress, with the task and the amount last, that adds to what is there} */
    String addProgress() {
        return "INSERT INTO mcpass_progress (account_type, account_uuid, pass_id, task, amount) VALUES (?, ?, ?, ?, ?)"
            + (this == MYSQL ? " ON DUPLICATE KEY UPDATE amount = amount + VALUES(amount)"
                : " ON CONFLICT (account_type, account_uuid, pass_id, task) "
                    + "DO UPDATE SET amount = mcpass_progress.amount + excluded.amount");
    }

    /** {@return the insert of a pass, with its account and id, that leaves an owned pass alone} */
    String insertPass() {
        String insert = " INTO mcpass_accounts (account_type, account_uuid, mcpass_id) VALUES (?, ?, ?)";
        return this == MYSQL ? "INSERT IGNORE" + insert
            : "INSERT" + insert + " ON CONFLICT (account_type, account_uuid, mcpass_id) DO NOTHING";
    }

    /** {@return the {@code SET} expression that adds a bound amount to the points, from 0 up to the largest {@code int}} */
    String addPoints() {
        return "points = " + greatest + "(0, " + least + "(" + Integer.MAX_VALUE + ", points + ?))";
    }

    /** {@return the upsert of a definition's head texture, with (id, texture) parameters} */
    String upsertHeadTexture() {
        return "INSERT INTO mcpass_id (id, head_texture) VALUES (?, ?)" + onConflict("id", "head_texture");
    }

    /** {@return the upsert of an item page, with (pass id, page, contents) parameters} */
    String upsertItems() {
        return "INSERT INTO mcpass_items (pass_id, " + indexColumn + ", contents) VALUES (?, ?, ?)"
            + onConflict("pass_id, " + indexColumn, "contents");
    }

    private String onConflict(String key, String column) {
        return (this == MYSQL
            ? " ON DUPLICATE KEY UPDATE " + column + " = VALUES(" + column + ")"
            : " ON CONFLICT (" + key + ") DO UPDATE SET " + column + " = excluded." + column)
            + ", updated_at = CURRENT_TIMESTAMP";
    }
}
