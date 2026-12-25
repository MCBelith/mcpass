package io.github.mcbelith.mcpass.common.db;

import io.github.mcengine.mclibs.api.account.Account;
import io.github.mcbelith.mcpass.api.model.MCPass;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Collection;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * End-to-end tests running {@link SQLiteDB} against a real database file through
 * the SQLite JDBC driver, covering schema creation and every pass flow the
 * plugin uses — including the "only one active pass" guarantee.
 */
class SQLiteDBRoundTripTest {

    @TempDir
    Path tempDir;

    private SQLiteDB db;
    private Account owner;

    @BeforeEach
    void openDatabase() {
        db = new SQLiteDB(tempDir.resolve("test.db").toString());
        db.initializeSchema().join();
        owner = Account.player(UUID.randomUUID());
    }

    @AfterEach
    void closeDatabase() {
        db.shutdown();
    }

    @Test
    @DisplayName("Schema initialization is idempotent")
    void schemaIsIdempotent() {
        db.initializeSchema().join();
    }

    @Test
    @DisplayName("Passes are created once, owned, and default to inactive with zero points")
    void createAndOwn() {
        db.createPass(owner, "season1").join();
        db.createPass(owner, "season1").join(); // idempotent
        assertTrue(db.hasPass(owner, "season1").join());
        assertFalse(db.hasPass(owner, "season2").join());

        Collection<MCPass> passes = db.getPasses(owner).join();
        assertEquals(1, passes.size());
        MCPass pass = passes.iterator().next();
        assertEquals("season1", pass.getMcpassId());
        assertFalse(pass.isActive());
        assertEquals(0, pass.getPoints());
        assertNull(pass.getTimeEnd());
        assertEquals(owner, pass.getAccount());
    }

    @Test
    @DisplayName("Only one pass can be active at a time")
    void singleActivePass() {
        db.createPass(owner, "season1").join();
        db.createPass(owner, "season2").join();
        db.createPass(owner, "season3").join();

        db.setActivePass(owner, "season1").join();
        assertEquals("season1", db.getActivePass(owner).join().orElseThrow().getMcpassId());

        // Switching activates the new pass and deactivates the previous one.
        db.setActivePass(owner, "season2").join();
        Optional<MCPass> active = db.getActivePass(owner).join();
        assertEquals("season2", active.orElseThrow().getMcpassId());

        long activeCount = db.getPasses(owner).join().stream().filter(MCPass::isActive).count();
        assertEquals(1, activeCount);

        db.clearActivePass(owner).join();
        assertFalse(db.getActivePass(owner).join().isPresent());
        assertEquals(0, db.getPasses(owner).join().stream().filter(MCPass::isActive).count());
    }

    @Test
    @DisplayName("Points add atomically and never drop below zero")
    void pointsFlows() {
        db.createPass(owner, "season1").join();

        db.addPoints(owner, "season1", 50).join();
        assertEquals(50, db.getPass(owner, "season1").join().orElseThrow().getPoints());

        db.addPoints(owner, "season1", -20).join();
        assertEquals(30, db.getPass(owner, "season1").join().orElseThrow().getPoints());

        // Clamped: cannot go negative.
        db.addPoints(owner, "season1", -100).join();
        assertEquals(0, db.getPass(owner, "season1").join().orElseThrow().getPoints());

        db.setPoints(owner, "season1", 123).join();
        assertEquals(123, db.getPass(owner, "season1").join().orElseThrow().getPoints());

        // Capped: a total past the largest int would read as another number.
        db.addPoints(owner, "season1", Integer.MAX_VALUE).join();
        assertEquals(Integer.MAX_VALUE, db.getPass(owner, "season1").join().orElseThrow().getPoints());

        db.setPoints(owner, "season1", -5).join();
        assertEquals(0, db.getPass(owner, "season1").join().orElseThrow().getPoints());
    }

    @Test
    @DisplayName("Time end sets and clears")
    void timeEndFlows() {
        db.createPass(owner, "season1").join();
        Instant end = Instant.now().plus(7, ChronoUnit.DAYS).truncatedTo(ChronoUnit.SECONDS);

        db.setTimeEnd(owner, "season1", end).join();
        assertEquals(end, db.getPass(owner, "season1").join().orElseThrow().getTimeEnd());

        db.setTimeEnd(owner, "season1", null).join();
        assertNull(db.getPass(owner, "season1").join().orElseThrow().getTimeEnd());
    }

    @Test
    @DisplayName("Missing rows resolve to neutral fallbacks")
    void missingRows() {
        assertFalse(db.getPass(owner, "nope").join().isPresent());
        assertTrue(db.getPasses(owner).join().isEmpty());
        assertFalse(db.getActivePass(owner).join().isPresent());
        assertFalse(db.hasPass(owner, "nope").join());
    }

    @Test
    @DisplayName("Passes are isolated per account")
    void perAccountIsolation() {
        Account other = Account.player(UUID.randomUUID());
        // The raw DB setActivePass assumes ownership, so create the pass first
        // (the provider layer is what create-then-activates in one call).
        db.createPass(owner, "season1").join();
        db.setActivePass(owner, "season1").join();
        db.createPass(other, "season1").join();

        assertTrue(db.getActivePass(owner).join().isPresent());
        // A different account that owns the same pass code is unaffected.
        assertFalse(db.getActivePass(other).join().isPresent());
    }

    @Test
    @DisplayName("Two account types with the same UUID own separate passes")
    void accountTypeIsPartOfTheKey() {
        Account clan = new Account("clan", owner.uuid());
        db.createPass(owner, "season1").join();
        db.setActivePass(owner, "season1").join();
        db.createPass(clan, "season1").join();

        assertFalse(db.getActivePass(clan).join().isPresent());
        assertEquals(clan, db.getPass(clan, "season1").join().orElseThrow().getAccount());
        assertEquals(1, db.getPasses(clan).join().size());
    }

    @Test
    @DisplayName("Shutdown waits for the writes already asked for")
    void shutdownWaitsForWrites() {
        Account account = Account.player(UUID.randomUUID());
        String file = tempDir.resolve("shutdown.db").toString();
        SQLiteDB closing = new SQLiteDB(file);
        closing.initializeSchema().join();
        closing.createPass(account, "vip").join();
        for (int i = 0; i < 200; i++) {
            closing.addPoints(account, "vip", 1);
        }
        closing.shutdown();

        SQLiteDB reopened = new SQLiteDB(file);
        assertEquals(200, reopened.getPass(account, "vip").join().orElseThrow().getPoints());
        reopened.shutdown();
    }
}
