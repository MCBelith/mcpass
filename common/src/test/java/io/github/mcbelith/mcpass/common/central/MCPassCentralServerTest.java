package io.github.mcbelith.mcpass.common.central;

import com.sun.net.httpserver.HttpServer;
import io.github.mcbelith.mcpass.api.db.PassRewardStore;
import io.github.mcbelith.mcpass.api.model.MCPass;
import io.github.mcbelith.mcpass.api.model.MCPassDefinition;
import io.github.mcbelith.mcpass.api.model.PassSeason;
import io.github.mcbelith.mcpass.api.model.RewardSlot;
import io.github.mcengine.mclibs.api.account.Account;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Checks every path and body of {@link MCPassCentralServer} against a local HTTP server. */
class MCPassCentralServerTest {

    private static final Account PLAYER = Account.player(UUID.fromString("00000000-0000-0000-0000-000000000001"));
    private static final String PASSES = "/api/mcpass/accounts/player/" + PLAYER.uuid() + "/passes";
    private static final String DEFINITIONS = "/api/mcpass/definitions";
    private static final String PASS = "{\"id\":7,\"accountType\":\"player\",\"accountUuid\":\"" + PLAYER.uuid()
        + "\",\"mcpassId\":\"vip\",\"active\":true,\"points\":5,\"timeEnd\":\"2027-01-01T00:00:00Z\",\"level\":2}";
    private static final String DEFINITION = "{\"id\":\"vip\",\"headTexture\":\"tex\",\"currency\":\"star\","
        + "\"levelCost\":10,\"maxLevel\":50}";

    private HttpServer server;
    private MCPassCentralServer central;
    private volatile int status = 204;
    private volatile String reply = "";
    private volatile String request;
    private volatile String token;

    @BeforeEach
    void start() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/", exchange -> {
            token = exchange.getRequestHeaders().getFirst("Authorization");
            String body = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
            request = exchange.getRequestMethod() + " " + exchange.getRequestURI() + (body.isEmpty() ? "" : " " + body);
            byte[] bytes = reply.getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(status, bytes.length == 0 ? -1 : bytes.length);
            exchange.getResponseBody().write(bytes);
            exchange.close();
        });
        server.start();
        central = new MCPassCentralServer("http://127.0.0.1:" + server.getAddress().getPort(), "secret", 5);
    }

    @AfterEach
    void stop() {
        central.shutdown();
        server.stop(0);
    }

    @Test
    void changesUseTheirRoutes() {
        sends("POST " + PASSES + " {\"mcpassId\":\"vip\",\"accountType\":\"player\",\"accountUuid\":\""
            + PLAYER.uuid() + "\"}", central.createPass(PLAYER, "vip"));
        assertEquals("Bearer secret", token);
        sends("PUT " + PASSES + "/active {\"mcpassId\":\"vip\"}", central.setActivePass(PLAYER, "vip"));
        sends("DELETE " + PASSES + "/active", central.clearActivePass(PLAYER));
        sends("POST " + PASSES + "/vip/points {\"amount\":-3}", central.addPoints(PLAYER, "vip", -3));
        sends("PUT " + PASSES + "/vip/points {\"points\":0}", central.setPoints(PLAYER, "vip", -1));
        sends("PUT " + PASSES + "/vip/time-end {\"timeEnd\":\"1970-01-01T00:00:00Z\"}",
            central.setTimeEnd(PLAYER, "vip", Instant.EPOCH));
        sends("PUT " + PASSES + "/vip/time-end {\"timeEnd\":null}", central.setTimeEnd(PLAYER, "vip", null));
        sends("PUT " + DEFINITIONS + "/gold%20pass {\"headTexture\":\"\"}",
            central.savePassDefinition("gold pass", null));
        sends("PUT " + DEFINITIONS + "/vip/items/2 {\"contents\":\"abc\"}", central.savePassItems("vip", 2, "abc"));
        sends("PUT " + DEFINITIONS + "/vip/currency {\"currency\":\"star\",\"levelCost\":10,\"maxLevel\":50}",
            central.savePassCurrency("vip", "star", 10, 50));
    }

    @Test
    void aLevelMovesOnlyFromTheExpectedOne() {
        assertTrue(central.compareAndSetLevel(PLAYER, "vip", 1, 2).join());
        assertEquals("POST " + PASSES + "/vip/level {\"expected\":1,\"level\":2}", request);
        status = 409;
        assertFalse(central.compareAndSetLevel(PLAYER, "vip", 1, 2).join());
    }

    @Test
    void rewardsUseTheirRoutes() {
        PassRewardStore rewards = central.rewards();
        RewardSlot slot = new RewardSlot(2, 44);
        sends("PUT " + DEFINITIONS + "/vip/season {\"startsAt\":5,\"endsAt\":null,\"cost\":\"points:1\"}",
            rewards.saveSeason("vip", new PassSeason(Instant.ofEpochMilli(5), null, "points:1")));
        sends("PUT " + DEFINITIONS + "/vip/costs/2/44 {\"cost\":\"free\"}", rewards.saveCost("vip", slot, "free"));
        sends("DELETE " + DEFINITIONS + "/vip/costs/2/44", rewards.saveCost("vip", slot, null));
        sends("DELETE " + PASSES + "/vip/rewards/2/44", rewards.releaseReward(PLAYER, "vip", slot));
        sends("POST " + PASSES + "/vip/progress {\"amounts\":{\"kill:cow\":3}}",
            rewards.addProgress(PLAYER, "vip", Map.of("kill:cow", 3L)));
        sends("DELETE " + DEFINITIONS + "/vip", rewards.deletePass("vip"));

        status = 200;
        reply = "{\"changed\":true}";
        assertTrue(rewards.claimReward(PLAYER, "vip", slot).join());
        assertEquals("POST " + PASSES + "/vip/rewards/2/44 {}", request);
        assertTrue(rewards.collectReward(PLAYER, "vip", slot, true).join());
        assertEquals("PUT " + PASSES + "/vip/rewards/2/44 {\"collected\":true}", request);
        reply = "{\"changed\":false}";
        assertFalse(rewards.takePoints(PLAYER, "vip", 9).join());
        assertEquals("POST " + PASSES + "/vip/points/take {\"points\":9}", request);

        reply = "{\"startsAt\":null,\"endsAt\":7,\"cost\":\"\"}";
        assertEquals(new PassSeason(null, Instant.ofEpochMilli(7), ""), rewards.getSeason("vip").join().orElseThrow());
        reply = "[{\"page\":2,\"slot\":44,\"cost\":\"free\"}]";
        assertEquals(Map.of(slot, "free"), rewards.getCosts("vip").join());
        reply = "[{\"page\":2,\"slot\":44,\"collected\":true}]";
        assertEquals(Map.of(slot, true), rewards.getRewards(PLAYER, "vip").join());
        reply = "{\"kill:cow\":3}";
        assertEquals(Map.of("kill:cow", 3L), rewards.getProgress(PLAYER, "vip").join());

        status = 404;
        assertTrue(rewards.getSeason("vip").join().isEmpty());
        status = 500;
        assertThrows(CompletionException.class, () -> rewards.takePoints(PLAYER, "vip", 9).join());
    }

    @Test
    void readsUseTheirRoutesAndFields() {
        status = 200;
        reply = PASS;
        MCPass pass = central.getPass(PLAYER, "vip").join().orElseThrow();
        assertEquals("GET " + PASSES + "/vip", request);
        assertEquals(PLAYER, pass.getAccount());
        assertEquals("vip", pass.getMcpassId());
        assertTrue(pass.isActive());
        assertEquals(5, pass.getPoints());
        assertEquals(2, pass.getLevel());
        assertEquals(Instant.parse("2027-01-01T00:00:00Z"), pass.getTimeEnd());
        assertTrue(central.getActivePass(PLAYER).join().isPresent());
        assertEquals("GET " + PASSES + "/active", request);

        reply = "[" + PASS + "]";
        assertEquals(1, central.getPasses(PLAYER).join().size());
        assertEquals("GET " + PASSES, request);

        reply = DEFINITION;
        MCPassDefinition definition = central.getPassDefinition("vip").join().orElseThrow();
        assertEquals("GET " + DEFINITIONS + "/vip", request);
        assertEquals(List.of("tex", "star", 10L, 50), List.of(definition.getHeadTexture(), definition.getCurrency(),
            definition.getLevelCost(), definition.getMaxLevel()));
        reply = "[" + DEFINITION + "]";
        assertEquals(1, central.getPassDefinitions().join().size());
        assertEquals("GET " + DEFINITIONS, request);

        reply = "{\"contents\":\"abc\"}";
        assertEquals("abc", central.getPassItems("vip", 2).join().orElseThrow());
        assertEquals("GET " + DEFINITIONS + "/vip/items/2", request);
        reply = "{\"pages\":3}";
        assertEquals(3, central.getPassItemPageCount("vip").join());
        assertEquals("GET " + DEFINITIONS + "/vip/items/pages", request);
    }

    @Test
    void unknownItemsAreEmptyAndTheirChangesFail() {
        status = 404;
        assertTrue(central.getPass(PLAYER, "vip").join().isEmpty());
        assertTrue(central.getActivePass(PLAYER).join().isEmpty());
        assertTrue(central.getPassDefinition("vip").join().isEmpty());
        assertTrue(central.getPassItems("vip", 1).join().isEmpty());
        assertThrows(CompletionException.class, () -> central.setPoints(PLAYER, "vip", 1).join());
        assertThrows(CompletionException.class, () -> central.compareAndSetLevel(PLAYER, "vip", 1, 2).join());
    }

    @Test
    void aServerWithoutTheRoutesIsNotTakenForAnEmptyOne() {
        status = 404;
        assertThrows(CompletionException.class, () -> central.getPassDefinitions().join());
    }

    private void sends(String expected, CompletableFuture<Void> change) {
        change.join();
        assertEquals(expected, request);
    }
}
