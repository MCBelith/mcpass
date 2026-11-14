package io.github.mcbelith.mcpass.common;

import io.github.mcbelith.mcpass.api.model.Account;
import io.github.mcbelith.mcpass.common.db.SQLiteDB;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests the {@link MCPassProvider} facade over a real SQLite backend: pass code
 * lowercasing, the create-then-activate flow, and RAM active-pass cache sync.
 */
class MCPassProviderTest {

    @TempDir
    Path tempDir;

    private SQLiteDB db;
    private MCPassProvider provider;
    private Account owner;

    @BeforeEach
    void setUp() {
        db = new SQLiteDB(tempDir.resolve("provider.db").toString());
        db.initializeSchema().join();
        provider = new MCPassProvider(db);
        owner = Account.player(UUID.randomUUID());
        MCPassManager.clearCache();
    }

    @AfterEach
    void tearDown() {
        provider.shutdown();
    }

    @Test
    @DisplayName("hasDatabase reflects provider initialization")
    void hasDatabase() {
        assertTrue(MCPassProvider.hasDatabase());
    }

    @Test
    @DisplayName("Pass codes are stored lower-cased")
    void codesLowercased() {
        provider.createPass(owner, "Season1").join();
        assertTrue(provider.hasPass(owner, "SEASON1").join());
        assertEquals("season1", provider.getPasses(owner).join().iterator().next().getMcpassId());
    }

    @Test
    @DisplayName("setActivePass creates the pass, activates it, and caches it")
    void setActivePassFlow() {
        provider.setActivePass(owner, "Season1").join();

        assertEquals("season1", provider.getActivePass(owner).join().orElseThrow().getMcpassId());
        assertEquals("season1", provider.getCachedActivePass(owner).orElseThrow());

        provider.setActivePass(owner, "season2").join();
        assertEquals("season2", provider.getActivePass(owner).join().orElseThrow().getMcpassId());
        assertEquals("season2", provider.getCachedActivePass(owner).orElseThrow());
        assertEquals(1, provider.getPasses(owner).join().stream().filter(p -> p.isActive()).count());

        provider.clearActivePass(owner).join();
        assertFalse(provider.getActivePass(owner).join().isPresent());
        assertFalse(provider.getCachedActivePass(owner).isPresent());
    }

    @Test
    @DisplayName("Points flow through the provider")
    void pointsFlow() {
        provider.setActivePass(owner, "season1").join();
        provider.addPoints(owner, "season1", 40).join();
        provider.addPoints(owner, "season1", -10).join();
        assertEquals(30, provider.getPass(owner, "season1").join().orElseThrow().getPoints());
    }
}
