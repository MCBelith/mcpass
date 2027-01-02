package io.github.mcbelith.mcpass.common.central;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import io.github.mcbelith.mcpass.api.db.IMCPassDB;
import io.github.mcbelith.mcpass.api.db.PassRewardStore;
import io.github.mcbelith.mcpass.api.model.MCPass;
import io.github.mcbelith.mcpass.api.model.MCPassDefinition;
import io.github.mcengine.mclibs.api.account.Account;
import io.github.mcengine.mclibs.common.central.CentralHttpClient;
import io.github.mcengine.mclibs.common.central.CentralServerException;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;

/**
 * Stores passes on the MCEngine central server, under {@code /api/mcpass}, which owns
 * the data and the schema for the whole network.
 */
public class MCPassCentralServer implements IMCPassDB {

    private static final String PREFIX = "/api/mcpass";
    private static final String DEFINITIONS = PREFIX + "/definitions";
    private static final int NOT_FOUND = 404;
    private static final int CONFLICT = 409;

    private final CentralHttpClient http;
    private final int timeoutSeconds;
    private final PassRewardStore rewards;

    /** The changes still on their way, waited for on shutdown. */
    private final Set<CompletableFuture<?>> pendingWrites = ConcurrentHashMap.newKeySet();

    /**
     * Creates the backend.
     * @param baseUrl The server URL, such as {@code https://server.com}.
     * @param token An issued key of the server, which signs every request, or its master key.
     * @param timeoutSeconds The connect and request timeout in seconds.
     * @throws IllegalArgumentException When the URL is neither https nor http to this machine,
     *                                  or the key is damaged.
     */
    public MCPassCentralServer(String baseUrl, String token, int timeoutSeconds) {
        this.http = new CentralHttpClient(baseUrl, token, Duration.ofSeconds(timeoutSeconds));
        this.timeoutSeconds = timeoutSeconds;
        this.rewards = new CentralPassRewards(http, this::track);
    }

    /** Checks that the server answers; it creates its own schema. */
    @Override
    public CompletableFuture<Void> initializeSchema() {
        return http.checkHealth();
    }

    @Override
    public CompletableFuture<Void> createPass(Account account, String mcpassId) {
        JsonObject body = body("mcpassId", mcpassId);
        body.addProperty("accountType", account.type());
        body.addProperty("accountUuid", account.uuid().toString());
        return write("POST", passes(account), body);
    }

    @Override
    public CompletableFuture<Optional<MCPass>> getPass(Account account, String mcpassId) {
        return http.read(pass(account, mcpassId), Optional.empty(),
            json -> Optional.of(CentralPassJson.pass(json, account)));
    }

    @Override
    public CompletableFuture<Collection<MCPass>> getPasses(Account account) {
        return http.read(passes(account), List.of(),
            json -> CentralPassJson.list(json, element -> CentralPassJson.pass(element, account)));
    }

    @Override
    public CompletableFuture<Optional<MCPass>> getActivePass(Account account) {
        return http.read(active(account), Optional.empty(),
            json -> Optional.of(CentralPassJson.pass(json, account)));
    }

    @Override
    public CompletableFuture<Boolean> hasPass(Account account, String mcpassId) {
        return getPass(account, mcpassId).thenApply(Optional::isPresent);
    }

    @Override
    public CompletableFuture<Void> setActivePass(Account account, String mcpassId) {
        return write("PUT", active(account), body("mcpassId", mcpassId));
    }

    @Override
    public CompletableFuture<Void> clearActivePass(Account account) {
        return write("DELETE", active(account), null);
    }

    @Override
    public CompletableFuture<Void> addPoints(Account account, String mcpassId, int amount) {
        return write("POST", pass(account, mcpassId) + "/points", body("amount", amount));
    }

    @Override
    public CompletableFuture<Void> setPoints(Account account, String mcpassId, int points) {
        return write("PUT", pass(account, mcpassId) + "/points", body("points", Math.max(0, points)));
    }

    @Override
    public CompletableFuture<Void> setTimeEnd(Account account, String mcpassId, Instant timeEnd) {
        return write("PUT", pass(account, mcpassId) + "/time-end",
            body("timeEnd", timeEnd == null ? null : timeEnd.toString()));
    }

    /**
     * {@inheritDoc}
     *
     * <p>The server answers 409 when the pass was no longer at {@code expected}.</p>
     */
    @Override
    public CompletableFuture<Boolean> compareAndSetLevel(Account account, String mcpassId, int expected, int next) {
        String path = pass(account, mcpassId) + "/level";
        JsonObject body = body("expected", expected);
        body.addProperty("level", Math.max(0, next));
        return track(http.send("POST", path, body).thenApply(response -> {
            if (response.statusCode() / 100 != 2 && response.statusCode() != CONFLICT) {
                throw new CentralServerException("POST", path, response.statusCode());
            }
            return response.statusCode() != CONFLICT;
        }));
    }

    @Override
    public CompletableFuture<Void> savePassDefinition(String passId, String headTexture) {
        return write("PUT", definition(passId), body("headTexture", headTexture == null ? "" : headTexture));
    }

    @Override
    public CompletableFuture<Optional<MCPassDefinition>> getPassDefinition(String passId) {
        return http.read(definition(passId), Optional.empty(),
            json -> Optional.of(CentralPassJson.definition(json)));
    }

    @Override
    public CompletableFuture<Collection<MCPassDefinition>> getPassDefinitions() {
        return http.<Collection<MCPassDefinition>>read(DEFINITIONS, null,
            json -> CentralPassJson.list(json, CentralPassJson::definition)).thenApply(definitions -> {
                if (definitions == null) {
                    // No definitions are an empty list, so 404 is a server without these routes.
                    throw new CentralServerException("GET", DEFINITIONS, NOT_FOUND);
                }
                return definitions;
            });
    }

    @Override
    public CompletableFuture<Void> renamePass(String passId, String name) {
        return write("PUT", definition(passId) + "/name", body("name", name));
    }

    @Override
    public CompletableFuture<Void> savePassItems(String passId, int page, String contentsBase64) {
        return write("PUT", definition(passId) + "/items/" + page,
            body("contents", contentsBase64 == null ? "" : contentsBase64));
    }

    @Override
    public CompletableFuture<Optional<String>> getPassItems(String passId, int page) {
        return http.read(definition(passId) + "/items/" + page, Optional.empty(),
            json -> Optional.ofNullable(CentralPassJson.field(
                json.getAsJsonObject(), "contents", null, JsonElement::getAsString)));
    }

    @Override
    public CompletableFuture<Integer> getPassItemPageCount(String passId) {
        return http.read(definition(passId) + "/items/pages", 0,
            json -> CentralPassJson.field(json.getAsJsonObject(), "pages", 0, JsonElement::getAsInt));
    }

    @Override
    public CompletableFuture<Void> savePassCurrency(String passId, String currency, long levelCost, int maxLevel) {
        JsonObject body = body("currency", currency == null ? "" : currency);
        body.addProperty("levelCost", Math.max(0L, levelCost));
        body.addProperty("maxLevel", Math.max(0, maxLevel));
        return write("PUT", definition(passId) + "/currency", body);
    }

    @Override
    public PassRewardStore rewards() {
        return rewards;
    }

    /** Waits for the changes still on their way, then closes the client. */
    @Override
    public void shutdown() {
        CompletableFuture.allOf(pendingWrites.toArray(CompletableFuture[]::new))
            .completeOnTimeout(null, timeoutSeconds, TimeUnit.SECONDS)
            .exceptionally(error -> null)
            .join();
        http.close();
    }

    private CompletableFuture<Void> write(String method, String path, JsonObject body) {
        return track(http.write(method, path, body));
    }

    private <T> CompletableFuture<T> track(CompletableFuture<T> write) {
        pendingWrites.add(write);
        write.whenComplete((result, error) -> pendingWrites.remove(write));
        return write;
    }

    private static JsonObject body(String name, String value) {
        JsonObject body = new JsonObject();
        body.addProperty(name, value);
        return body;
    }

    private static JsonObject body(String name, int value) {
        JsonObject body = new JsonObject();
        body.addProperty(name, value);
        return body;
    }

    private static String passes(Account account) {
        return PREFIX + "/accounts/" + encode(account.type()) + "/" + account.uuid() + "/passes";
    }

    static String pass(Account account, String mcpassId) {
        return passes(account) + "/" + encode(mcpassId);
    }

    private static String active(Account account) {
        return passes(account) + "/active";
    }

    static String definition(String passId) {
        return DEFINITIONS + "/" + encode(passId);
    }

    /** Encodes one path segment, where a space is {@code %20} and not {@code +}. */
    private static String encode(String segment) {
        return URLEncoder.encode(segment, StandardCharsets.UTF_8).replace("+", "%20");
    }
}
