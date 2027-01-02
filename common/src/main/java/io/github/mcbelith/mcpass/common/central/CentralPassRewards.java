package io.github.mcbelith.mcpass.common.central;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import io.github.mcbelith.mcpass.api.db.PassRewardStore;
import io.github.mcbelith.mcpass.api.model.PassSeason;
import io.github.mcbelith.mcpass.api.model.RewardSlot;
import io.github.mcengine.mclibs.api.account.Account;
import io.github.mcengine.mclibs.common.central.CentralHttpClient;
import io.github.mcengine.mclibs.common.central.CentralServerException;

import java.time.Instant;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;
import java.util.function.Function;

/** The rewards of passes on the central server, 1.17.0 or newer. */
final class CentralPassRewards implements PassRewardStore {

    private final CentralHttpClient http;
    private final Consumer<CompletableFuture<?>> track;

    /**
     * @param http Sends the requests.
     * @param track Is told every change on its way, so that it is waited for on shutdown.
     */
    CentralPassRewards(CentralHttpClient http, Consumer<CompletableFuture<?>> track) {
        this.http = http;
        this.track = track;
    }

    /** The server creates its own schema. */
    @Override
    public CompletableFuture<Void> initializeRewards() {
        return CompletableFuture.completedFuture(null);
    }

    @Override
    public CompletableFuture<Void> saveSeason(String passId, PassSeason season) {
        JsonObject body = new JsonObject();
        body.addProperty("startsAt", millis(season.starts()));
        body.addProperty("endsAt", millis(season.ends()));
        body.addProperty("cost", season.cost());
        return write("PUT", MCPassCentralServer.definition(passId) + "/season", body);
    }

    @Override
    public CompletableFuture<Optional<PassSeason>> getSeason(String passId) {
        return http.read(MCPassCentralServer.definition(passId) + "/season", Optional.empty(), json -> {
            JsonObject season = json.getAsJsonObject();
            return Optional.of(new PassSeason(instant(season, "startsAt"), instant(season, "endsAt"),
                CentralPassJson.field(season, "cost", "", JsonElement::getAsString)));
        });
    }

    @Override
    public CompletableFuture<Void> saveCost(String passId, RewardSlot slot, String cost) {
        String path = MCPassCentralServer.definition(passId) + "/costs" + place(slot);
        if (cost == null) {
            return write("DELETE", path, null);
        }
        JsonObject body = new JsonObject();
        body.addProperty("cost", cost);
        return write("PUT", path, body);
    }

    @Override
    public CompletableFuture<Map<RewardSlot, String>> getCosts(String passId) {
        return bySlot(MCPassCentralServer.definition(passId) + "/costs", row -> row.get("cost").getAsString());
    }

    @Override
    public CompletableFuture<Boolean> claimReward(Account account, String passId, RewardSlot slot) {
        return changed("POST", rewards(account, passId) + place(slot), new JsonObject());
    }

    @Override
    public CompletableFuture<Void> releaseReward(Account account, String passId, RewardSlot slot) {
        return write("DELETE", rewards(account, passId) + place(slot), null);
    }

    @Override
    public CompletableFuture<Boolean> collectReward(Account account, String passId, RewardSlot slot, boolean collected) {
        JsonObject body = new JsonObject();
        body.addProperty("collected", collected);
        return changed("PUT", rewards(account, passId) + place(slot), body);
    }

    @Override
    public CompletableFuture<Map<RewardSlot, Boolean>> getRewards(Account account, String passId) {
        return bySlot(rewards(account, passId), row -> row.get("collected").getAsBoolean());
    }

    @Override
    public CompletableFuture<Boolean> takePoints(Account account, String passId, int points) {
        JsonObject body = new JsonObject();
        body.addProperty("points", points);
        return changed("POST", MCPassCentralServer.pass(account, passId) + "/points/take", body);
    }

    @Override
    public CompletableFuture<Void> addProgress(Account account, String passId, Map<String, Long> amounts) {
        JsonObject tasks = new JsonObject();
        amounts.forEach(tasks::addProperty);
        JsonObject body = new JsonObject();
        body.add("amounts", tasks);
        return write("POST", MCPassCentralServer.pass(account, passId) + "/progress", body);
    }

    @Override
    public CompletableFuture<Map<String, Long>> getProgress(Account account, String passId) {
        return http.read(MCPassCentralServer.pass(account, passId) + "/progress", Map.of(), json -> {
            Map<String, Long> progress = new HashMap<>();
            json.getAsJsonObject().entrySet().forEach(task -> progress.put(task.getKey(), task.getValue().getAsLong()));
            return progress;
        });
    }

    @Override
    public CompletableFuture<Void> deletePass(String passId) {
        return write("DELETE", MCPassCentralServer.definition(passId), null);
    }

    private <T> CompletableFuture<Map<RewardSlot, T>> bySlot(String path, Function<JsonObject, T> value) {
        return http.read(path, Map.of(), json -> {
            Map<RewardSlot, T> values = new TreeMap<>();
            json.getAsJsonArray().forEach(element -> {
                JsonObject row = element.getAsJsonObject();
                values.put(new RewardSlot(row.get("page").getAsInt(), row.get("slot").getAsInt()), value.apply(row));
            });
            return values;
        });
    }

    private CompletableFuture<Void> write(String method, String path, JsonObject body) {
        CompletableFuture<Void> write = http.write(method, path, body);
        track.accept(write);
        return write;
    }

    /** Sends a change the server answers with whether it was made. */
    private CompletableFuture<Boolean> changed(String method, String path, JsonObject body) {
        CompletableFuture<Boolean> change = http.send(method, path, body).thenApply(response -> {
            if (response.statusCode() / 100 != 2) {
                throw new CentralServerException(method, path, response.statusCode());
            }
            return JsonParser.parseString(response.body()).getAsJsonObject().get("changed").getAsBoolean();
        });
        track.accept(change);
        return change;
    }

    private static String rewards(Account account, String passId) {
        return MCPassCentralServer.pass(account, passId) + "/rewards";
    }

    private static String place(RewardSlot slot) {
        return "/" + slot.page() + "/" + slot.number();
    }

    private static Long millis(Instant at) {
        return at == null ? null : at.toEpochMilli();
    }

    private static Instant instant(JsonObject season, String name) {
        return CentralPassJson.field(season, name, null, value -> Instant.ofEpochMilli(value.getAsLong()));
    }
}
