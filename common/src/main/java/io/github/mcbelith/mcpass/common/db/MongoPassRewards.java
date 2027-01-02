package io.github.mcbelith.mcpass.common.db;

import com.mongodb.client.MongoCollection;
import com.mongodb.client.MongoDatabase;
import com.mongodb.client.model.Filters;
import com.mongodb.client.model.IndexOptions;
import com.mongodb.client.model.Indexes;
import com.mongodb.client.model.UpdateOptions;
import com.mongodb.client.model.Updates;
import io.github.mcbelith.mcpass.api.db.PassRewardStore;
import io.github.mcbelith.mcpass.api.model.PassSeason;
import io.github.mcbelith.mcpass.api.model.RewardSlot;
import io.github.mcengine.mclibs.api.account.Account;
import org.bson.Document;
import org.bson.conversions.Bson;

import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import java.util.function.Supplier;

/** The rewards of passes in MongoDB, in collections of the same names and fields as the SQL tables. */
final class MongoPassRewards implements PassRewardStore {

    private static final String TYPE = "account_type";
    private static final String UUID = "account_uuid";
    private static final String PASS = "pass_id";
    private static final UpdateOptions UPSERT = new UpdateOptions().upsert(true);

    private final MongoDatabase database;
    private final MongoCollection<Document> seasons;
    private final MongoCollection<Document> costs;
    private final MongoCollection<Document> rewards;
    private final MongoCollection<Document> progress;
    private final Executor executor;

    MongoPassRewards(MongoDatabase database, Executor executor) {
        this.database = database;
        this.seasons = database.getCollection("mcpass_seasons");
        this.costs = database.getCollection("mcpass_costs");
        this.rewards = database.getCollection("mcpass_rewards");
        this.progress = database.getCollection("mcpass_progress");
        this.executor = executor;
    }

    @Override
    public CompletableFuture<Void> initializeRewards() {
        return run(() -> {
            IndexOptions unique = new IndexOptions().unique(true);
            seasons.createIndex(Indexes.ascending(PASS), unique);
            costs.createIndex(Indexes.ascending(PASS, "page", "slot"), unique);
            rewards.createIndex(Indexes.ascending(TYPE, UUID, PASS, "page", "slot"), unique);
            progress.createIndex(Indexes.ascending(TYPE, UUID, PASS, "task"), unique);
        });
    }

    @Override
    public CompletableFuture<Void> saveSeason(String passId, PassSeason season) {
        return run(() -> seasons.updateOne(Filters.eq(PASS, passId), Updates.combine(
            Updates.set("starts_at", millis(season.starts())), Updates.set("ends_at", millis(season.ends())),
            Updates.set("cost", season.cost())), UPSERT));
    }

    @Override
    public CompletableFuture<Optional<PassSeason>> getSeason(String passId) {
        return supply(() -> Optional.ofNullable(seasons.find(Filters.eq(PASS, passId)).first()).map(row ->
            new PassSeason(instant(row.getLong("starts_at")), instant(row.getLong("ends_at")), row.getString("cost"))));
    }

    @Override
    public CompletableFuture<Void> saveCost(String passId, RewardSlot slot, String cost) {
        Bson place = at(Filters.eq(PASS, passId), slot);
        return run(() -> {
            if (cost == null) {
                costs.deleteOne(place);
            } else {
                costs.updateOne(place, Updates.set("cost", cost), UPSERT);
            }
        });
    }

    @Override
    public CompletableFuture<Map<RewardSlot, String>> getCosts(String passId) {
        return supply(() -> {
            Map<RewardSlot, String> found = new TreeMap<>();
            costs.find(Filters.eq(PASS, passId)).forEach(row -> found.put(slot(row), row.getString("cost")));
            return found;
        });
    }

    @Override
    public CompletableFuture<Boolean> claimReward(Account account, String passId, RewardSlot slot) {
        return supply(() -> rewards.updateOne(at(of(account, passId), slot), Updates.combine(
            Updates.setOnInsert("is_collected", false),
            Updates.setOnInsert("unlocked_at", System.currentTimeMillis())), UPSERT).getUpsertedId() != null);
    }

    @Override
    public CompletableFuture<Void> releaseReward(Account account, String passId, RewardSlot slot) {
        return run(() -> rewards.deleteOne(at(of(account, passId), slot)));
    }

    @Override
    public CompletableFuture<Boolean> collectReward(Account account, String passId, RewardSlot slot, boolean collected) {
        return supply(() -> rewards.updateOne(
            Filters.and(at(of(account, passId), slot), Filters.eq("is_collected", !collected)),
            Updates.set("is_collected", collected)).getModifiedCount() == 1);
    }

    @Override
    public CompletableFuture<Map<RewardSlot, Boolean>> getRewards(Account account, String passId) {
        return supply(() -> {
            Map<RewardSlot, Boolean> found = new TreeMap<>();
            rewards.find(of(account, passId)).forEach(row -> found.put(slot(row), row.getBoolean("is_collected")));
            return found;
        });
    }

    @Override
    public CompletableFuture<Boolean> takePoints(Account account, String passId, int points) {
        Bson enough = Filters.and(Filters.eq(TYPE, account.type()), Filters.eq(UUID, account.uuid().toString()),
            Filters.eq("mcpass_id", passId), Filters.gte("points", points));
        return supply(() -> database.getCollection("mcpass_accounts").updateOne(enough,
            Updates.combine(Updates.inc("points", -points), Updates.currentDate("updated_at"))).getModifiedCount() == 1);
    }

    @Override
    public CompletableFuture<Void> addProgress(Account account, String passId, Map<String, Long> amounts) {
        return run(() -> amounts.forEach((task, amount) -> progress.updateOne(
            Filters.and(of(account, passId), Filters.eq("task", task)), Updates.inc("amount", amount), UPSERT)));
    }

    @Override
    public CompletableFuture<Map<String, Long>> getProgress(Account account, String passId) {
        return supply(() -> {
            Map<String, Long> found = new HashMap<>();
            progress.find(of(account, passId)).forEach(row -> found.put(row.getString("task"), row.getLong("amount")));
            return found;
        });
    }

    @Override
    public CompletableFuture<Void> deletePass(String passId) {
        return run(() -> {
            for (MongoCollection<Document> rows : List.of(progress, rewards, costs, seasons,
                    database.getCollection("mcpass_items"))) {
                rows.deleteMany(Filters.eq(PASS, passId));
            }
            database.getCollection("mcpass_accounts").deleteMany(Filters.eq("mcpass_id", passId));
            database.getCollection("mcpass_id").deleteOne(Filters.eq("_id", passId));
        });
    }

    private static Bson of(Account account, String passId) {
        return Filters.and(Filters.eq(TYPE, account.type()), Filters.eq(UUID, account.uuid().toString()),
            Filters.eq(PASS, passId));
    }

    private static Bson at(Bson rows, RewardSlot slot) {
        return Filters.and(rows, Filters.eq("page", slot.page()), Filters.eq("slot", slot.number()));
    }

    private static RewardSlot slot(Document row) {
        return new RewardSlot(row.getInteger("page"), row.getInteger("slot"));
    }

    private static Long millis(Instant at) {
        return at == null ? null : at.toEpochMilli();
    }

    private static Instant instant(Long millis) {
        return millis == null ? null : Instant.ofEpochMilli(millis);
    }

    private CompletableFuture<Void> run(Runnable work) {
        return CompletableFuture.runAsync(work, executor);
    }

    private <T> CompletableFuture<T> supply(Supplier<T> work) {
        return CompletableFuture.supplyAsync(work, executor);
    }
}
