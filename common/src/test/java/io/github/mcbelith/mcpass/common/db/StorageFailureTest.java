package io.github.mcbelith.mcpass.common.db;

import com.mongodb.MongoTimeoutException;
import com.mongodb.client.MongoClient;
import com.mongodb.client.MongoCollection;
import com.mongodb.client.MongoDatabase;
import com.sun.net.httpserver.HttpServer;
import io.github.mcbelith.mcpass.api.db.IMCPassDB;
import io.github.mcbelith.mcpass.common.central.MCPassCentralServer;
import io.github.mcengine.mclibs.api.account.Account;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.file.Path;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * Checks that every storage call that did not work fails its future: a write
 * that was lost, or an empty page that was never read, must not look like a
 * success.
 */
class StorageFailureTest {

    @Test
    @DisplayName("SQL calls fail when the database cannot be opened")
    void sql(@TempDir Path directory) {
        // A directory is not a database file.
        everyCallFails(new SQLiteDB(directory.toString()));
    }

    @Test
    @DisplayName("MongoDB calls fail when the server is away")
    void mongo() {
        MongoCollection<?> collection = mock(MongoCollection.class, call -> {
            throw new MongoTimeoutException("no server");
        });
        MongoDatabase database = mock(MongoDatabase.class);
        when(database.getCollection(anyString())).thenAnswer(call -> collection);
        MongoClient client = mock(MongoClient.class);
        when(client.getDatabase(anyString())).thenReturn(database);
        everyCallFails(new MongoDB(client, "mcpass"));
    }

    @Test
    @DisplayName("Central calls fail when the server refuses them")
    void central() throws IOException {
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/", exchange -> {
            exchange.sendResponseHeaders(500, -1);
            exchange.close();
        });
        server.start();
        try {
            everyCallFails(new MCPassCentralServer(
                "http://127.0.0.1:" + server.getAddress().getPort(), "token", 5));
        } finally {
            server.stop(0);
        }
    }

    private static void everyCallFails(IMCPassDB db) {
        Account account = Account.player(UUID.randomUUID());
        Map<String, CompletableFuture<?>> calls = new LinkedHashMap<>();
        calls.put("createPass", db.createPass(account, "vip"));
        calls.put("getPass", db.getPass(account, "vip"));
        calls.put("getPasses", db.getPasses(account));
        calls.put("getActivePass", db.getActivePass(account));
        calls.put("hasPass", db.hasPass(account, "vip"));
        calls.put("setActivePass", db.setActivePass(account, "vip"));
        calls.put("clearActivePass", db.clearActivePass(account));
        calls.put("addPoints", db.addPoints(account, "vip", 5));
        calls.put("setPoints", db.setPoints(account, "vip", 5));
        calls.put("setTimeEnd", db.setTimeEnd(account, "vip", Instant.EPOCH));
        calls.put("compareAndSetLevel", db.compareAndSetLevel(account, "vip", 0, 1));
        calls.put("savePassDefinition", db.savePassDefinition("vip", ""));
        calls.put("getPassDefinition", db.getPassDefinition("vip"));
        calls.put("getPassDefinitions", db.getPassDefinitions());
        calls.put("savePassItems", db.savePassItems("vip", 1, "x"));
        calls.put("getPassItems", db.getPassItems("vip", 1));
        calls.put("getPassItemPageCount", db.getPassItemPageCount("vip"));
        calls.put("savePassCurrency", db.savePassCurrency("vip", "star", 1, 1));
        try {
            calls.forEach((name, call) -> assertThrows(CompletionException.class, call::join, name));
        } finally {
            db.shutdown();
        }
    }
}
