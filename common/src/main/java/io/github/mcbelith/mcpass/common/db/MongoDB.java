package io.github.mcbelith.mcpass.common.db;

import com.mongodb.client.MongoClient;
import com.mongodb.client.MongoClients;
import com.mongodb.client.MongoCollection;
import com.mongodb.client.MongoDatabase;
import com.mongodb.client.model.Filters;
import com.mongodb.client.model.IndexOptions;
import com.mongodb.client.model.Indexes;
import com.mongodb.client.model.Sorts;
import com.mongodb.client.model.UpdateOptions;
import com.mongodb.client.model.Updates;
import io.github.mcbelith.mcpass.api.db.IMCPassDB;
import io.github.mcbelith.mcpass.api.db.PassRewardStore;
import io.github.mcbelith.mcpass.api.model.MCPass;
import io.github.mcbelith.mcpass.api.model.MCPassDefinition;
import io.github.mcbelith.mcpass.common.model.SimpleMCPass;
import io.github.mcbelith.mcpass.common.model.SimpleMCPassDefinition;
import io.github.mcengine.mclibs.api.account.Account;
import org.bson.Document;
import org.bson.conversions.Bson;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Date;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Supplier;

/**
 * Stores passes in MongoDB: one document per pass in {@code mcpass_accounts},
 * per definition in {@code mcpass_id} and per item page in {@code mcpass_items}.
 *
 * <p>Documents have no numeric id, so {@link MCPass#getId()} is {@code -1}.</p>
 */
public class MongoDB implements IMCPassDB {

    private static final String ACCOUNT_TYPE = "account_type";
    private static final String ACCOUNT_UUID = "account_uuid";
    private static final String PASS = "mcpass_id";
    private static final String ACTIVE = "is_active";
    private static final String POINTS = "points";
    private static final String LEVEL = "level";
    private static final String CREATED_AT = "created_at";
    private static final String UPDATED_AT = "updated_at";
    private static final UpdateOptions UPSERT = new UpdateOptions().upsert(true);

    private final MongoClient client;
    private final MongoCollection<Document> accounts;
    private final MongoCollection<Document> passes;
    private final MongoCollection<Document> definitions;
    private final MongoCollection<Document> items;
    private final PassRewardStore rewards;
    private final ExecutorService executor =
        Executors.newFixedThreadPool(4, Thread.ofPlatform().daemon().name("MCPass-MongoDB-", 1).factory());

    /**
     * Creates the backend.
     * @param uri The connection URI, such as {@code mongodb://localhost:27017}.
     * @param dbName The database name.
     */
    public MongoDB(String uri, String dbName) {
        this(MongoClients.create(uri), dbName);
    }

    /**
     * Creates the backend on a client, which it closes on shutdown.
     * @param client The client.
     * @param dbName The database name.
     */
    MongoDB(MongoClient client, String dbName) {
        this.client = client;
        MongoDatabase database = client.getDatabase(dbName);
        this.accounts = database.getCollection("accounts");
        this.passes = database.getCollection("mcpass_accounts");
        this.definitions = database.getCollection("mcpass_id");
        this.items = database.getCollection("mcpass_items");
        this.rewards = new MongoPassRewards(database, executor);
    }

    @Override
    public CompletableFuture<Void> initializeSchema() {
        return run(() -> {
            passes.createIndex(Indexes.ascending(ACCOUNT_TYPE, ACCOUNT_UUID, PASS),
                new IndexOptions().name("uq_mcpass_accounts_account").unique(true));
            items.createIndex(Indexes.ascending("pass_id", "index"), new IndexOptions().unique(true));
        });
    }

    @Override
    public CompletableFuture<Void> createPass(Account account, String mcpassId) {
        return run(() -> {
            ensureAccount(account);
            Date now = new Date();
            passes.updateOne(pass(account, mcpassId), Updates.combine(
                Updates.setOnInsert(ACTIVE, false),
                Updates.setOnInsert(POINTS, 0),
                Updates.setOnInsert(LEVEL, 0),
                Updates.setOnInsert("time_end", null),
                Updates.setOnInsert(CREATED_AT, now),
                Updates.setOnInsert(UPDATED_AT, now)), UPSERT);
        });
    }

    @Override
    public CompletableFuture<Optional<MCPass>> getPass(Account account, String mcpassId) {
        return supply(() ->
            Optional.ofNullable(passes.find(pass(account, mcpassId)).first()).map(MongoDB::toPass));
    }

    @Override
    public CompletableFuture<Collection<MCPass>> getPasses(Account account) {
        return supply(() ->
            passes.find(owner(account)).map(MongoDB::toPass).into(new ArrayList<>()));
    }

    @Override
    public CompletableFuture<Optional<MCPass>> getActivePass(Account account) {
        return supply(() ->
            Optional.ofNullable(passes.find(Filters.and(owner(account), Filters.eq(ACTIVE, true))).first())
                .map(MongoDB::toPass));
    }

    @Override
    public CompletableFuture<Boolean> hasPass(Account account, String mcpassId) {
        return getPass(account, mcpassId).thenApply(Optional::isPresent);
    }

    @Override
    public CompletableFuture<Void> setActivePass(Account account, String mcpassId) {
        // One update, so that two calls at once cannot leave two active passes.
        return run(() -> passes.updateMany(owner(account), compute(ACTIVE,
            new Document("$eq", List.of("$" + PASS, new Document("$literal", mcpassId))))));
    }

    @Override
    public CompletableFuture<Void> clearActivePass(Account account) {
        return run(() -> passes.updateMany(owner(account), touch(Updates.set(ACTIVE, false))));
    }

    @Override
    public CompletableFuture<Void> addPoints(Account account, String mcpassId, int amount) {
        // A long amount makes the database add in 64 bits, so the sum cannot overflow before it is capped.
        Document sum = new Document("$add", List.of("$" + POINTS, (long) amount));
        Document capped = new Document("$max", List.of(0, new Document("$min", List.of(Integer.MAX_VALUE, sum))));
        return run(() -> passes.updateOne(pass(account, mcpassId), compute(POINTS, new Document("$toInt", capped))));
    }

    @Override
    public CompletableFuture<Void> setPoints(Account account, String mcpassId, int points) {
        return run(() ->
            passes.updateOne(pass(account, mcpassId), touch(Updates.set(POINTS, Math.max(0, points)))));
    }

    @Override
    public CompletableFuture<Void> setTimeEnd(Account account, String mcpassId, Instant timeEnd) {
        return run(() -> passes.updateOne(pass(account, mcpassId),
            touch(Updates.set("time_end", timeEnd == null ? null : Date.from(timeEnd)))));
    }

    @Override
    public CompletableFuture<Boolean> compareAndSetLevel(Account account, String mcpassId, int expected, int next) {
        return supply(() -> passes.updateOne(
            Filters.and(pass(account, mcpassId), Filters.eq(LEVEL, expected)),
            touch(Updates.set(LEVEL, Math.max(0, next)))).getModifiedCount() == 1);
    }

    @Override
    public CompletableFuture<Void> savePassDefinition(String passId, String headTexture) {
        return run(() -> definitions.updateOne(Filters.eq("_id", passId),
            upsert(Updates.set("head_texture", headTexture == null ? "" : headTexture)), UPSERT));
    }

    @Override
    public CompletableFuture<Optional<MCPassDefinition>> getPassDefinition(String passId) {
        return supply(() ->
            Optional.ofNullable(definitions.find(Filters.eq("_id", passId)).first())
                .map(MongoDB::toDefinition));
    }

    @Override
    public CompletableFuture<Collection<MCPassDefinition>> getPassDefinitions() {
        return supply(() -> definitions.find().sort(Sorts.ascending("_id"))
            .map(MongoDB::toDefinition).into(new ArrayList<>()));
    }

    @Override
    public CompletableFuture<Void> renamePass(String passId, String name) {
        return run(() -> definitions.updateOne(Filters.eq("_id", passId), touch(Updates.set("name", name))));
    }

    @Override
    public CompletableFuture<Void> savePassItems(String passId, int page, String contentsBase64) {
        return run(() -> items.updateOne(page(passId, page),
            upsert(Updates.set("contents", contentsBase64 == null ? "" : contentsBase64)), UPSERT));
    }

    @Override
    public CompletableFuture<Optional<String>> getPassItems(String passId, int page) {
        return supply(() -> Optional.ofNullable(items.find(page(passId, page)).first())
            .map(document -> document.getString("contents")));
    }

    @Override
    public CompletableFuture<Integer> getPassItemPageCount(String passId) {
        return supply(() -> Optional.ofNullable(
                items.find(Filters.eq("pass_id", passId)).sort(Sorts.descending("index")).first())
            .map(document -> document.getInteger("index")).orElse(0));
    }

    @Override
    public CompletableFuture<Void> savePassCurrency(String passId, String currency, long levelCost, int maxLevel) {
        return run(() -> definitions.updateOne(Filters.eq("_id", passId), touch(Updates.combine(
            Updates.set("currency", currency == null ? "" : currency),
            Updates.set("level_cost", Math.max(0L, levelCost)),
            Updates.set("max_level", Math.max(0, maxLevel))))));
    }

    @Override
    public PassRewardStore rewards() {
        return rewards;
    }

    @Override
    public void shutdown() {
        SqlRunner.finish(executor);
        client.close();
    }

    /**
     * Inserts the shared account document unless it exists, in the shape every
     * account-keyed plugin writes: {@code _id} {@code {type}_{uuid}}, the type,
     * the UUID, and ISO-8601 times.
     */
    private void ensureAccount(Account account) {
        String now = Instant.now().toString();
        accounts.updateOne(Filters.eq("_id", account.type() + "_" + account.uuid()), Updates.combine(
            Updates.setOnInsert(ACCOUNT_TYPE, account.type()),
            Updates.setOnInsert(ACCOUNT_UUID, account.uuid().toString()),
            Updates.setOnInsert(CREATED_AT, now),
            Updates.setOnInsert(UPDATED_AT, now)), UPSERT);
    }

    private static Bson owner(Account account) {
        return Filters.and(Filters.eq(ACCOUNT_TYPE, account.type()),
            Filters.eq(ACCOUNT_UUID, account.uuid().toString()));
    }

    /** An upsert with this filter also stores its three fields. */
    private static Bson pass(Account account, String mcpassId) {
        return Filters.and(owner(account), Filters.eq(PASS, mcpassId));
    }

    private static Bson page(String passId, int page) {
        return Filters.and(Filters.eq("pass_id", passId), Filters.eq("index", page));
    }

    private static Bson touch(Bson change) {
        return Updates.combine(change, Updates.currentDate(UPDATED_AT));
    }

    /** Sets a field to what an expression over the document gives, in one step. */
    private static List<Bson> compute(String field, Document expression) {
        return List.of(new Document("$set", new Document(field, expression).append(UPDATED_AT, "$$NOW")));
    }

    private static Bson upsert(Bson change) {
        return Updates.combine(touch(change), Updates.setOnInsert(CREATED_AT, new Date()));
    }

    private static MCPass toPass(Document document) {
        Date end = document.getDate("time_end");
        return new SimpleMCPass(-1L,
            new Account(document.getString(ACCOUNT_TYPE), UUID.fromString(document.getString(ACCOUNT_UUID))),
            document.getString(PASS), document.getBoolean(ACTIVE, false), document.getInteger(POINTS, 0),
            end == null ? null : end.toInstant(), document.getInteger(LEVEL, 0));
    }

    private static MCPassDefinition toDefinition(Document document) {
        // A definition that never sold levels has none of the three fields.
        Long cost = document.getLong("level_cost");
        return new SimpleMCPassDefinition(document.getString("_id"), document.getString("head_texture"),
            document.getString("currency"), cost == null ? 0L : cost, document.getInteger("max_level", 0),
            document.getString("name"));
    }

    private CompletableFuture<Void> run(Runnable work) {
        return CompletableFuture.runAsync(work, executor);
    }

    private <T> CompletableFuture<T> supply(Supplier<T> work) {
        return CompletableFuture.supplyAsync(work, executor);
    }
}
