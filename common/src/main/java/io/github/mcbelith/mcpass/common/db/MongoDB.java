package io.github.mcbelith.mcpass.common.db;

import com.mongodb.client.MongoClient;
import com.mongodb.client.MongoClients;
import com.mongodb.client.MongoCollection;
import com.mongodb.client.MongoDatabase;
import com.mongodb.client.model.Filters;
import com.mongodb.client.model.IndexOptions;
import com.mongodb.client.model.Sorts;
import com.mongodb.client.model.UpdateOptions;
import com.mongodb.client.model.Updates;
import io.github.mcbelith.mcpass.api.db.IMCPassDB;
import io.github.mcbelith.mcpass.api.model.Account;
import io.github.mcbelith.mcpass.api.model.AccountTypes;
import io.github.mcbelith.mcpass.api.model.MCPass;
import io.github.mcbelith.mcpass.api.model.MCPassDefinition;
import io.github.mcbelith.mcpass.common.model.SimpleMCPass;
import io.github.mcbelith.mcpass.common.model.SimpleMCPassDefinition;
import org.bson.Document;
import org.bson.conversions.Bson;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Supplier;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * MongoDB implementation of {@link IMCPassDB}.
 *
 * <p>Each pass is one document in the {@code mcpass} collection, keyed by a
 * unique {@code (account_type, account_uuid, mcpass_id)} index. Every operation runs
 * asynchronously on a dedicated daemon executor.</p>
 *
 * <p>Failure semantics mirror the other backends: reads resolve to their
 * neutral fallback and writes complete normally after logging, while
 * {@link #createPass}, {@link #setActivePass}, and {@link #initializeSchema}
 * complete exceptionally so callers can react. Because MongoDB documents are
 * keyed by an {@code ObjectId} rather than a numeric auto-increment column,
 * {@link MCPass#getId()} is reported as {@code -1} for this backend.</p>
 */
public class MongoDB implements IMCPassDB {

    /**
     * Logger for driver and command failures.
     */
    private static final Logger LOGGER = Logger.getLogger(MongoDB.class.getName());

    /**
     * The field holding the owning account's type.
     */
    private static final String ACCOUNT_TYPE = "account_type";

    /**
     * The field holding the owning account's UUID.
     */
    private static final String ACCOUNT_UUID = "account_uuid";

    /**
     * The unique index on the account key and pass id.
     */
    private static final String ACCOUNT_INDEX = "uq_mcpass_accounts_account";

    /**
     * The owner field documents carried before 0.6.0.
     */
    private static final String LEGACY_IDENTITY_UUID = "identity_uuid";

    /**
     * The default name of the unique index documents carried before 0.6.0.
     */
    private static final String LEGACY_INDEX = "identity_uuid_1_mcpass_id_1";

    /**
     * The level field of a pass document; documents written before 0.8.0 lack
     * it and read as level 0.
     */
    private static final String LEVEL = "level";

    /**
     * The client owning the connection pool, or null when a database handle
     * was injected directly for tests.
     */
    private final MongoClient mongoClient;

    /**
     * The database holding the MCPass collection.
     */
    private final MongoDatabase database;

    /**
     * Dedicated executor running every database operation off the game thread.
     */
    private final ExecutorService executor;

    /**
     * Creates a MongoDB backend for the given connection string.
     * @param uri The MongoDB connection URI, e.g. {@code mongodb://localhost:27017}.
     * @param dbName The database name.
     */
    public MongoDB(String uri, String dbName) {
        this.mongoClient = MongoClients.create(uri);
        this.database = this.mongoClient.getDatabase(dbName);
        this.executor = createExecutor();
    }

    /**
     * Creates a backend around an existing database handle, used by tests.
     * @param database The database handle.
     */
    protected MongoDB(MongoDatabase database) {
        this.mongoClient = null;
        this.database = database;
        this.executor = createExecutor();
    }

    /**
     * Builds the daemon worker pool shared by every operation.
     * @return The executor service.
     */
    private static ExecutorService createExecutor() {
        AtomicInteger counter = new AtomicInteger(1);
        return Executors.newFixedThreadPool(4, runnable -> {
            Thread thread = new Thread(runnable, "MCPass-MongoDB-" + counter.getAndIncrement());
            thread.setDaemon(true);
            return thread;
        });
    }

    /**
     * Returns the pass ownership collection handle.
     * @return The {@code mcpass_accounts} collection.
     */
    private MongoCollection<Document> passes() {
        return database.getCollection("mcpass_accounts");
    }

    /**
     * Returns the pass definition collection handle.
     * @return The {@code mcpass_id} collection, keyed by pass id in {@code _id}.
     */
    private MongoCollection<Document> definitions() {
        return database.getCollection("mcpass_id");
    }

    /**
     * Returns the editor item pages collection handle.
     * @return The {@code mcpass_items} collection.
     */
    private MongoCollection<Document> items() {
        return database.getCollection("mcpass_items");
    }

    /** {@inheritDoc} */
    @Override
    public CompletableFuture<Void> initializeSchema() {
        return CompletableFuture.runAsync(() -> {
            migrateLegacyIdentityKeys();
            passes().createIndex(
                new Document(ACCOUNT_TYPE, 1).append(ACCOUNT_UUID, 1).append("mcpass_id", 1),
                new IndexOptions().name(ACCOUNT_INDEX).unique(true));
            items().createIndex(
                new Document("pass_id", 1).append("index", 1),
                new IndexOptions().unique(true));
        }, executor);
    }

    /** {@inheritDoc} */
    @Override
    public CompletableFuture<Void> createPass(Account account, String mcpassId) {
        return CompletableFuture.runAsync(() -> {
            Date now = new Date();
            Bson filter = Filters.and(owner(account), Filters.eq("mcpass_id", mcpassId));
            Bson insert = Updates.combine(
                Updates.setOnInsert(ACCOUNT_TYPE, account.type()),
                Updates.setOnInsert(ACCOUNT_UUID, account.uuid().toString()),
                Updates.setOnInsert("mcpass_id", mcpassId),
                Updates.setOnInsert("is_active", false),
                Updates.setOnInsert("points", 0),
                Updates.setOnInsert(LEVEL, 0),
                Updates.setOnInsert("time_end", null),
                Updates.setOnInsert("created_at", now),
                Updates.setOnInsert("updated_at", now));
            passes().updateOne(filter, insert, new UpdateOptions().upsert(true));
        }, executor);
    }

    /** {@inheritDoc} */
    @Override
    public CompletableFuture<Optional<MCPass>> getPass(Account account, String mcpassId) {
        return supplyAsync(Optional.empty(), () -> {
            Document doc = passes().find(Filters.and(
                owner(account),
                Filters.eq("mcpass_id", mcpassId))).first();
            return doc == null ? Optional.empty() : Optional.of(toPass(doc));
        });
    }

    /** {@inheritDoc} */
    @Override
    public CompletableFuture<Collection<MCPass>> getPasses(Account account) {
        return supplyAsync(Collections.emptyList(), () -> {
            List<MCPass> result = new ArrayList<>();
            for (Document doc : passes().find(owner(account))) {
                result.add(toPass(doc));
            }
            return result;
        });
    }

    /** {@inheritDoc} */
    @Override
    public CompletableFuture<Optional<MCPass>> getActivePass(Account account) {
        return supplyAsync(Optional.empty(), () -> {
            Document doc = passes().find(Filters.and(
                owner(account),
                Filters.eq("is_active", true))).first();
            return doc == null ? Optional.empty() : Optional.of(toPass(doc));
        });
    }

    /** {@inheritDoc} */
    @Override
    public CompletableFuture<Boolean> hasPass(Account account, String mcpassId) {
        return supplyAsync(Boolean.FALSE, () -> passes().countDocuments(Filters.and(
            owner(account),
            Filters.eq("mcpass_id", mcpassId))) > 0);
    }

    /** {@inheritDoc} */
    @Override
    public CompletableFuture<Void> setActivePass(Account account, String mcpassId) {
        return CompletableFuture.runAsync(() -> {
            passes().updateMany(owner(account),
                Updates.combine(Updates.set("is_active", false), Updates.currentDate("updated_at")));
            passes().updateOne(Filters.and(owner(account), Filters.eq("mcpass_id", mcpassId)),
                Updates.combine(Updates.set("is_active", true), Updates.currentDate("updated_at")));
        }, executor);
    }

    /** {@inheritDoc} */
    @Override
    public CompletableFuture<Void> clearActivePass(Account account) {
        return runAsync(() -> passes().updateMany(owner(account),
            Updates.combine(Updates.set("is_active", false), Updates.currentDate("updated_at"))));
    }

    /** {@inheritDoc} */
    @Override
    public CompletableFuture<Void> addPoints(Account account, String mcpassId, int amount) {
        return runAsync(() -> {
            Bson filter = Filters.and(owner(account), Filters.eq("mcpass_id", mcpassId));
            passes().updateOne(filter, Updates.combine(Updates.inc("points", amount), Updates.currentDate("updated_at")));
            // Clamp any total that dropped below zero back up to zero.
            passes().updateOne(Filters.and(filter, Filters.lt("points", 0)), Updates.set("points", 0));
        });
    }

    /** {@inheritDoc} */
    @Override
    public CompletableFuture<Void> setPoints(Account account, String mcpassId, int points) {
        int clamped = Math.max(0, points);
        return runAsync(() -> passes().updateOne(
            Filters.and(owner(account), Filters.eq("mcpass_id", mcpassId)),
            Updates.combine(Updates.set("points", clamped), Updates.currentDate("updated_at"))));
    }

    /** {@inheritDoc} */
    @Override
    public CompletableFuture<Void> setTimeEnd(Account account, String mcpassId, Instant timeEnd) {
        return runAsync(() -> passes().updateOne(
            Filters.and(owner(account), Filters.eq("mcpass_id", mcpassId)),
            Updates.combine(Updates.set("time_end", timeEnd == null ? null : Date.from(timeEnd)),
                Updates.currentDate("updated_at"))));
    }

    // --- Pass definitions and editor item pages ---

    /** {@inheritDoc} */
    @Override
    public CompletableFuture<Void> savePassDefinition(String passId, String headTexture) {
        String texture = headTexture == null ? "" : headTexture;
        return CompletableFuture.runAsync(() -> {
            Date now = new Date();
            Bson update = Updates.combine(
                Updates.setOnInsert("created_at", now),
                Updates.set("head_texture", texture),
                Updates.set("updated_at", now));
            definitions().updateOne(Filters.eq("_id", passId), update, new UpdateOptions().upsert(true));
        }, executor);
    }

    /** {@inheritDoc} */
    @Override
    public CompletableFuture<Optional<MCPassDefinition>> getPassDefinition(String passId) {
        return supplyAsync(Optional.empty(), () -> {
            Document doc = definitions().find(Filters.eq("_id", passId)).first();
            return doc == null ? Optional.empty() : Optional.of(toDefinition(doc));
        });
    }

    /** {@inheritDoc} */
    @Override
    public CompletableFuture<Collection<MCPassDefinition>> getPassDefinitions() {
        return supplyAsync(Collections.emptyList(), () -> {
            List<MCPassDefinition> result = new ArrayList<>();
            for (Document doc : definitions().find().sort(Sorts.ascending("_id"))) {
                result.add(toDefinition(doc));
            }
            return result;
        });
    }

    /** {@inheritDoc} */
    @Override
    public CompletableFuture<Void> savePassItems(String passId, int page, String contentsBase64) {
        String contents = contentsBase64 == null ? "" : contentsBase64;
        return runAsync(() -> {
            Date now = new Date();
            Bson filter = Filters.and(Filters.eq("pass_id", passId), Filters.eq("index", page));
            Bson update = Updates.combine(
                Updates.setOnInsert("created_at", now),
                Updates.set("contents", contents),
                Updates.set("updated_at", now));
            items().updateOne(filter, update, new UpdateOptions().upsert(true));
        });
    }

    /** {@inheritDoc} */
    @Override
    public CompletableFuture<Optional<String>> getPassItems(String passId, int page) {
        return supplyAsync(Optional.empty(), () -> {
            Document doc = items().find(Filters.and(
                Filters.eq("pass_id", passId), Filters.eq("index", page))).first();
            return doc == null ? Optional.empty() : Optional.ofNullable(doc.getString("contents"));
        });
    }

    /** {@inheritDoc} */
    @Override
    public CompletableFuture<Integer> getPassItemPageCount(String passId) {
        return supplyAsync(0, () -> {
            Document doc = items().find(Filters.eq("pass_id", passId))
                .sort(Sorts.descending("index")).first();
            return doc == null ? 0 : doc.getInteger("index", 0);
        });
    }

    /** {@inheritDoc} */
    @Override
    public CompletableFuture<Void> savePassCurrency(String passId, String currency, long levelCost, int maxLevel) {
        return CompletableFuture.runAsync(() -> definitions().updateOne(Filters.eq("_id", passId), Updates.combine(
            Updates.set("currency", currency == null ? "" : currency),
            Updates.set("level_cost", Math.max(0L, levelCost)),
            Updates.set("max_level", Math.max(0, maxLevel)),
            Updates.currentDate("updated_at"))), executor);
    }

    /** {@inheritDoc} */
    @Override
    public CompletableFuture<Boolean> compareAndSetLevel(Account account, String mcpassId, int expected, int next) {
        return CompletableFuture.supplyAsync(() -> {
            Bson atLevel = expected == 0
                ? Filters.or(Filters.eq(LEVEL, 0), Filters.exists(LEVEL, false))
                : Filters.eq(LEVEL, expected);
            return passes().updateOne(Filters.and(owner(account), Filters.eq("mcpass_id", mcpassId), atLevel),
                Updates.combine(Updates.set(LEVEL, Math.max(0, next)), Updates.currentDate("updated_at")))
                .getModifiedCount() == 1;
        }, executor);
    }

    /** {@inheritDoc} */
    @Override
    public void shutdown() {
        if (mongoClient != null) {
            mongoClient.close();
        }
        executor.shutdown();
    }

    // --- Internal helpers ---

    /**
     * Converts documents written before 0.6.0, keyed by {@code identity_uuid},
     * to the account key in place: {@code account_type} defaults to
     * {@code identity}, {@code account_uuid} takes the old identity UUID, and
     * {@code identity_uuid} and its unique index are removed. Documents already
     * converted are not matched, so running it again changes nothing.
     */
    private void migrateLegacyIdentityKeys() {
        long converted = passes().updateMany(Filters.exists(LEGACY_IDENTITY_UUID), List.of(
            new Document("$set", new Document(ACCOUNT_TYPE,
                    new Document("$ifNull", List.of("$" + ACCOUNT_TYPE, AccountTypes.IDENTITY)))
                .append(ACCOUNT_UUID,
                    new Document("$ifNull", List.of("$" + ACCOUNT_UUID, "$" + LEGACY_IDENTITY_UUID)))),
            new Document("$unset", LEGACY_IDENTITY_UUID))).getModifiedCount();
        for (Document index : passes().listIndexes()) {
            if (LEGACY_INDEX.equals(index.getString("name"))) {
                passes().dropIndex(LEGACY_INDEX);
            }
        }
        if (converted > 0) {
            LOGGER.info(() -> "Moved " + converted + " pass document(s) from identity_uuid to the account key");
        }
    }

    /**
     * Builds the filter selecting one account's pass documents.
     * @param account The owning account.
     * @return The {@code account_type} and {@code account_uuid} filter.
     */
    private static Bson owner(Account account) {
        return Filters.and(Filters.eq(ACCOUNT_TYPE, account.type()), Filters.eq(ACCOUNT_UUID, account.uuid().toString()));
    }

    /**
     * Deserializes a pass document into the immutable pass view. The numeric id
     * is always {@code -1} because MongoDB keys documents by {@code ObjectId}.
     * @param doc The pass document.
     * @return The pass view.
     */
    private static MCPass toPass(Document doc) {
        Account account = new Account(doc.getString(ACCOUNT_TYPE), UUID.fromString(doc.getString(ACCOUNT_UUID)));
        String mcpassId = doc.getString("mcpass_id");
        boolean active = doc.getBoolean("is_active", false);
        int points = doc.getInteger("points", 0);
        Date end = doc.get("time_end", Date.class);
        Instant timeEnd = end == null ? null : end.toInstant();
        return new SimpleMCPass(-1L, account, mcpassId, active, points, timeEnd, doc.getInteger(LEVEL, 0));
    }

    /**
     * Deserializes a pass definition document into the immutable definition view.
     * @param doc The definition document, keyed by pass id in {@code _id}.
     * @return The definition view.
     */
    private static MCPassDefinition toDefinition(Document doc) {
        String id = doc.getString("_id");
        String headTexture = doc.getString("head_texture");
        Object cost = doc.get("level_cost");
        return new SimpleMCPassDefinition(id, headTexture, doc.getString("currency"),
            cost instanceof Number number ? number.longValue() : 0L, doc.getInteger("max_level", 0));
    }

    /**
     * Runs a write asynchronously, logging any failure without failing the
     * returned future.
     * @param action The write to run.
     * @return A future that completes once the write finishes.
     */
    private CompletableFuture<Void> runAsync(Runnable action) {
        return CompletableFuture.runAsync(() -> {
            try {
                action.run();
            } catch (RuntimeException e) {
                LOGGER.log(Level.WARNING, "MongoDB write failed", e);
            }
        }, executor);
    }

    /**
     * Supplies a read asynchronously, returning a fallback on failure.
     * @param fallback The value to return if the read fails.
     * @param action The read to run.
     * @param <T> The result type.
     * @return A future with the result, or the fallback on failure.
     */
    @SuppressWarnings("unchecked")
    private <T> CompletableFuture<T> supplyAsync(Object fallback, Supplier<T> action) {
        return CompletableFuture.supplyAsync(() -> {
            try {
                return action.get();
            } catch (RuntimeException e) {
                LOGGER.log(Level.WARNING, "MongoDB read failed", e);
                return (T) fallback;
            }
        }, executor);
    }
}
