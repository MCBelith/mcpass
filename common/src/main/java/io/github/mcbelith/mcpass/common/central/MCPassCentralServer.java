package io.github.mcbelith.mcpass.common.central;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import io.github.mcbelith.mcpass.api.db.IMCPassDB;
import io.github.mcbelith.mcpass.api.model.Account;
import io.github.mcbelith.mcpass.api.model.MCPass;
import io.github.mcbelith.mcpass.api.model.MCPassDefinition;
import io.github.mcbelith.mcpass.common.model.SimpleMCPass;
import io.github.mcbelith.mcpass.common.model.SimpleMCPassDefinition;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.function.Function;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Central server implementation of {@link IMCPassDB}.
 *
 * <p>Instead of opening a database connection, every operation is a JSON call to
 * the MCPass central REST server, which owns the data for the whole network. A
 * single pooled {@link HttpClient} with keep-alive connections is reused for all
 * requests, and every call stays fully asynchronous on the client's executor, so
 * the game thread is never blocked.</p>
 *
 * <p>Failure semantics mirror the database backends: reads resolve to their
 * neutral fallback (empty optional, empty collection, or {@code false}) and
 * writes complete normally after logging, while {@link #createPass},
 * {@link #setActivePass}, and {@link #initializeSchema} complete exceptionally
 * so callers can react.</p>
 */
public class MCPassCentralServer implements IMCPassDB {

    /**
     * Logger for transport and protocol failures.
     */
    private static final Logger LOGGER = Logger.getLogger(MCPassCentralServer.class.getName());

    /**
     * JSON codec configured to keep explicit nulls, which the API uses to clear
     * a pass expiry.
     */
    private static final Gson GSON = new GsonBuilder().serializeNulls().create();

    /**
     * Shared HTTP client holding the connection pool for all requests.
     */
    private final HttpClient client;

    /**
     * Base URI of the central server, without a trailing slash.
     */
    private final URI baseUri;

    /**
     * Value of the Authorization header sent with every request.
     */
    private final String authHeader;

    /**
     * Per-request timeout.
     */
    private final Duration timeout;

    /**
     * Creates a client for the given central server.
     * @param baseUrl The base URL of the central server, e.g. {@code https://server.com}.
     * @param token The bearer token matching the server's read-write credential.
     * @param timeoutSeconds The connect and request timeout in seconds.
     */
    public MCPassCentralServer(String baseUrl, String token, int timeoutSeconds) {
        this.baseUri = URI.create(baseUrl.endsWith("/") ? baseUrl.substring(0, baseUrl.length() - 1) : baseUrl);
        this.authHeader = "Bearer " + token;
        this.timeout = Duration.ofSeconds(timeoutSeconds);
        // Redirects are never followed so the bearer token can only ever be
        // sent to the configured host.
        this.client = HttpClient.newBuilder()
            .connectTimeout(this.timeout)
            .followRedirects(HttpClient.Redirect.NEVER)
            .build();
    }

    /** {@inheritDoc} */
    @Override
    public CompletableFuture<Void> initializeSchema() {
        HttpRequest request = HttpRequest.newBuilder(baseUri.resolve(baseUri.getPath() + "/health"))
            .timeout(timeout)
            .GET()
            .build();
        return client.sendAsync(request, HttpResponse.BodyHandlers.ofString())
            .thenAccept(response -> {
                if (response.statusCode() != 200) {
                    throw new IllegalStateException("Central server health check failed with status " + response.statusCode());
                }
            });
    }

    /** {@inheritDoc} */
    @Override
    public CompletableFuture<Void> createPass(Account account, String mcpassId) {
        JsonObject body = new JsonObject();
        body.addProperty("accountType", account.type());
        body.addProperty("accountUuid", account.uuid().toString());
        body.addProperty("mcpassId", mcpassId);
        return send("POST", passesPath(account), body).thenAccept(response -> {
            if (response.statusCode() / 100 != 2) {
                throw new IllegalStateException("Failed to create pass on central server: status " + response.statusCode());
            }
        });
    }

    /** {@inheritDoc} */
    @Override
    public CompletableFuture<Optional<MCPass>> getPass(Account account, String mcpassId) {
        String path = passesPath(account) + "/" + enc(mcpassId);
        return read(path, Optional.empty(), json -> Optional.of(toPass(json.getAsJsonObject(), account)));
    }

    /** {@inheritDoc} */
    @Override
    public CompletableFuture<Collection<MCPass>> getPasses(Account account) {
        String path = passesPath(account);
        return read(path, Collections.emptyList(), json -> {
            List<MCPass> passes = new ArrayList<>();
            for (JsonElement element : json.getAsJsonArray()) {
                passes.add(toPass(element.getAsJsonObject(), account));
            }
            return passes;
        });
    }

    /** {@inheritDoc} */
    @Override
    public CompletableFuture<Optional<MCPass>> getActivePass(Account account) {
        String path = passesPath(account) + "/active";
        return read(path, Optional.empty(), json -> Optional.of(toPass(json.getAsJsonObject(), account)));
    }

    /** {@inheritDoc} */
    @Override
    public CompletableFuture<Boolean> hasPass(Account account, String mcpassId) {
        String path = passesPath(account) + "/" + enc(mcpassId);
        return send("GET", path, null)
            .thenApply(response -> response.statusCode() == 200)
            .exceptionally(ex -> {
                LOGGER.log(Level.WARNING, ex, () -> "GET " + path + " failed");
                return false;
            });
    }

    /** {@inheritDoc} */
    @Override
    public CompletableFuture<Void> setActivePass(Account account, String mcpassId) {
        JsonObject body = new JsonObject();
        body.addProperty("mcpassId", mcpassId);
        String path = passesPath(account) + "/active";
        return send("PUT", path, body).thenAccept(response -> {
            if (response.statusCode() / 100 != 2) {
                throw new IllegalStateException("Failed to set the active pass on central server: status " + response.statusCode());
            }
        });
    }

    /** {@inheritDoc} */
    @Override
    public CompletableFuture<Void> clearActivePass(Account account) {
        String path = passesPath(account) + "/active";
        return write("DELETE", path, null);
    }

    /** {@inheritDoc} */
    @Override
    public CompletableFuture<Void> addPoints(Account account, String mcpassId, int amount) {
        JsonObject body = new JsonObject();
        body.addProperty("amount", amount);
        String path = passesPath(account) + "/" + enc(mcpassId) + "/points";
        return write("POST", path, body);
    }

    /** {@inheritDoc} */
    @Override
    public CompletableFuture<Void> setPoints(Account account, String mcpassId, int points) {
        JsonObject body = new JsonObject();
        body.addProperty("points", Math.max(0, points));
        String path = passesPath(account) + "/" + enc(mcpassId) + "/points";
        return write("PUT", path, body);
    }

    /** {@inheritDoc} */
    @Override
    public CompletableFuture<Void> setTimeEnd(Account account, String mcpassId, Instant timeEnd) {
        JsonObject body = new JsonObject();
        body.addProperty("timeEnd", timeEnd == null ? null : timeEnd.toString());
        String path = passesPath(account) + "/" + enc(mcpassId) + "/time-end";
        return write("PUT", path, body);
    }

    /**
     * Pings the central server's unversioned liveness probe. The request itself
     * also serves as a wake-up signal for cold-started deployments. The returned
     * future always completes: it resolves to {@code true} on a 200 response and
     * to {@code false} on any other status, a transport failure, or a timeout.
     * @return A future resolving to whether the central server is online.
     */
    public CompletableFuture<Boolean> pingHealth() {
        HttpRequest request = HttpRequest.newBuilder(baseUri.resolve(baseUri.getPath() + "/health"))
            .timeout(timeout)
            .GET()
            .build();
        return client.sendAsync(request, HttpResponse.BodyHandlers.ofString())
            .thenApply(response -> response.statusCode() == 200)
            .orTimeout(timeout.toSeconds() + 5, TimeUnit.SECONDS)
            .exceptionally(ex -> false);
    }

    // --- Pass definitions and editor item pages ---

    /** {@inheritDoc} */
    @Override
    public CompletableFuture<Void> savePassDefinition(String passId, String headTexture) {
        JsonObject body = new JsonObject();
        body.addProperty("headTexture", headTexture == null ? "" : headTexture);
        return write("PUT", "/v1/definitions/" + enc(passId), body);
    }

    /** {@inheritDoc} */
    @Override
    public CompletableFuture<Optional<MCPassDefinition>> getPassDefinition(String passId) {
        return read("/v1/definitions/" + enc(passId), Optional.empty(),
            json -> Optional.of(toDefinition(json.getAsJsonObject())));
    }

    /** {@inheritDoc} */
    @Override
    public CompletableFuture<Collection<MCPassDefinition>> getPassDefinitions() {
        return read("/v1/definitions", Collections.emptyList(), json -> {
            List<MCPassDefinition> definitions = new ArrayList<>();
            for (JsonElement element : json.getAsJsonArray()) {
                definitions.add(toDefinition(element.getAsJsonObject()));
            }
            return definitions;
        });
    }

    /** {@inheritDoc} */
    @Override
    public CompletableFuture<Void> savePassItems(String passId, int page, String contentsBase64) {
        JsonObject body = new JsonObject();
        body.addProperty("contents", contentsBase64 == null ? "" : contentsBase64);
        return write("PUT", "/v1/definitions/" + enc(passId) + "/items/" + page, body);
    }

    /** {@inheritDoc} */
    @Override
    public CompletableFuture<Optional<String>> getPassItems(String passId, int page) {
        String path = "/v1/definitions/" + enc(passId) + "/items/" + page;
        return read(path, Optional.empty(), json -> {
            JsonObject o = json.getAsJsonObject();
            return o.has("contents") && !o.get("contents").isJsonNull()
                ? Optional.of(o.get("contents").getAsString())
                : Optional.empty();
        });
    }

    /** {@inheritDoc} */
    @Override
    public CompletableFuture<Integer> getPassItemPageCount(String passId) {
        String path = "/v1/definitions/" + enc(passId) + "/items/pages";
        return read(path, 0, json -> {
            JsonObject o = json.getAsJsonObject();
            return o.has("pages") && !o.get("pages").isJsonNull() ? o.get("pages").getAsInt() : 0;
        });
    }

    /** {@inheritDoc} */
    @Override
    public void shutdown() {
        client.close();
    }

    /** {@inheritDoc} */
    @Override
    public CompletableFuture<Void> savePassCurrency(String passId, String currency, long levelCost, int maxLevel) {
        JsonObject body = new JsonObject();
        body.addProperty("currency", currency == null ? "" : currency);
        body.addProperty("levelCost", Math.max(0L, levelCost));
        body.addProperty("maxLevel", Math.max(0, maxLevel));
        String path = "/v1/definitions/" + enc(passId) + "/currency";
        return send("PUT", path, body).thenAccept(response -> {
            if (response.statusCode() / 100 != 2) {
                throw new IllegalStateException("Failed to save the pass currency on central server: status " + response.statusCode());
            }
        });
    }

    /**
     * {@inheritDoc}
     *
     * <p>The server answers 2xx when it moved the level and 409 when the pass
     * was no longer at {@code expected}; any other status fails the future.</p>
     */
    @Override
    public CompletableFuture<Boolean> compareAndSetLevel(Account account, String mcpassId, int expected, int next) {
        JsonObject body = new JsonObject();
        body.addProperty("expected", expected);
        body.addProperty("level", Math.max(0, next));
        String path = passesPath(account) + "/" + enc(mcpassId) + "/level";
        return send("POST", path, body).thenApply(response -> {
            if (response.statusCode() / 100 == 2) {
                return true;
            }
            if (response.statusCode() == 409) {
                return false;
            }
            throw new IllegalStateException("Failed to change the pass level on central server: status " + response.statusCode());
        });
    }

    // --- Internal helpers ---

    /**
     * URL-encodes one path segment, using {@code %20} rather than {@code +} for
     * spaces so it is valid inside a URI path.
     * @param value The raw segment.
     * @return The encoded segment.
     */
    private static String enc(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8).replace("+", "%20");
    }

    /**
     * Sends one authenticated JSON request to the central server.
     * @param method The HTTP method.
     * @param path The API path relative to the base URL.
     * @param body The JSON body, or null for bodiless requests.
     * @return A future with the raw HTTP response.
     */
    private CompletableFuture<HttpResponse<String>> send(String method, String path, JsonObject body) {
        HttpRequest.BodyPublisher publisher = body == null
            ? HttpRequest.BodyPublishers.noBody()
            : HttpRequest.BodyPublishers.ofString(GSON.toJson(body));
        HttpRequest request = HttpRequest.newBuilder(baseUri.resolve(baseUri.getPath() + path))
            .timeout(timeout)
            .header("Authorization", authHeader)
            .header("Content-Type", "application/json")
            .method(method, publisher)
            .build();
        return client.sendAsync(request, HttpResponse.BodyHandlers.ofString());
    }

    /**
     * Runs a write call, logging any transport or protocol failure without
     * failing the returned future, matching the database backends' behaviour.
     * @param method The HTTP method.
     * @param path The API path.
     * @param body The JSON body, or null.
     * @return A future that completes when the write finishes.
     */
    private CompletableFuture<Void> write(String method, String path, JsonObject body) {
        return send(method, path, body)
            .thenAccept(response -> {
                if (response.statusCode() / 100 != 2) {
                    LOGGER.warning(() -> method + " " + path + " failed with status " + response.statusCode());
                }
            })
            .exceptionally(ex -> {
                LOGGER.log(Level.WARNING, ex, () -> method + " " + path + " failed");
                return null;
            });
    }

    /**
     * Runs a read call and parses the JSON payload, resolving to the given
     * fallback on 404, any other non-2xx status, or a transport failure.
     * @param path The API path.
     * @param fallback The neutral value used when the read fails.
     * @param parser Converts the response JSON into the result.
     * @param <T> The result type.
     * @return A future with the parsed result or the fallback.
     */
    @SuppressWarnings("unchecked")
    private <T> CompletableFuture<T> read(String path, Object fallback, Function<JsonElement, T> parser) {
        return send("GET", path, null)
            .thenApply(response -> {
                if (response.statusCode() == 200) {
                    return parser.apply(JsonParser.parseString(response.body()));
                }
                if (response.statusCode() != 404) {
                    LOGGER.warning(() -> "GET " + path + " failed with status " + response.statusCode());
                }
                return (T) fallback;
            })
            .exceptionally(ex -> {
                LOGGER.log(Level.WARNING, ex, () -> "GET " + path + " failed");
                return (T) fallback;
            });
    }

    /**
     * Builds the path of one account's passes.
     * @param account The owning account.
     * @return {@code /v1/accounts/{type}/{uuid}/passes}.
     */
    private static String passesPath(Account account) {
        return "/v1/accounts/" + enc(account.type()) + "/" + enc(account.uuid().toString()) + "/passes";
    }

    /**
     * Deserializes a pass from its JSON form.
     * @param o The JSON object with the pass fields.
     * @param requested The account the request was for, used when the answer names none.
     * @return The pass view.
     */
    private static MCPass toPass(JsonObject o, Account requested) {
        long id = o.has("id") && !o.get("id").isJsonNull() ? o.get("id").getAsLong() : -1L;
        Account account = requested;
        if (o.has("accountType") && o.has("accountUuid") && !o.get("accountType").isJsonNull() && !o.get("accountUuid").isJsonNull()) {
            account = new Account(o.get("accountType").getAsString(), UUID.fromString(o.get("accountUuid").getAsString()));
        }
        String mcpassId = o.get("mcpassId").getAsString();
        boolean active = o.has("active") && !o.get("active").isJsonNull() && o.get("active").getAsBoolean();
        int points = o.has("points") && !o.get("points").isJsonNull() ? o.get("points").getAsInt() : 0;
        Instant timeEnd = parseInstant(o.get("timeEnd"));
        int level = o.has("level") && !o.get("level").isJsonNull() ? o.get("level").getAsInt() : 0;
        return new SimpleMCPass(id, account, mcpassId, active, points, timeEnd, level);
    }

    /**
     * Deserializes a pass definition from its JSON form.
     * @param o The JSON object with the definition fields.
     * @return the definition view.
     */
    private static MCPassDefinition toDefinition(JsonObject o) {
        String id = o.get("id").getAsString();
        String headTexture = o.has("headTexture") && !o.get("headTexture").isJsonNull()
            ? o.get("headTexture").getAsString() : "";
        String currency = o.has("currency") && !o.get("currency").isJsonNull() ? o.get("currency").getAsString() : "";
        long levelCost = o.has("levelCost") && !o.get("levelCost").isJsonNull() ? o.get("levelCost").getAsLong() : 0L;
        int maxLevel = o.has("maxLevel") && !o.get("maxLevel").isJsonNull() ? o.get("maxLevel").getAsInt() : 0;
        return new SimpleMCPassDefinition(id, headTexture, currency, levelCost, maxLevel);
    }

    /**
     * Parses an ISO-8601 instant from a JSON member, mapping absent, JSON null,
     * or unparseable values to {@code null}.
     * @param element The JSON member, possibly null.
     * @return The parsed instant, or null.
     */
    private static Instant parseInstant(JsonElement element) {
        if (element == null || element.isJsonNull()) {
            return null;
        }
        try {
            return Instant.parse(element.getAsString());
        } catch (DateTimeParseException e) {
            return null;
        }
    }
}
