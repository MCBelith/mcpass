package io.github.mcbelith.mcpass.common.db;

import io.github.mcbelith.mcpass.api.model.Account;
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
    private Account identityId;

    @BeforeEach
    void openDatabase() {
        db = new SQLiteDB(tempDir.resolve("test.db").toString());
        db.initializeSchema().join();
        identityId = Account.identity(UUID.randomUUID());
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
        db.createPass(identityId, "season1").join();
        db.createPass(identityId, "season1").join(); // idempotent
        assertTrue(db.hasPass(identityId, "season1").join());
        assertFalse(db.hasPass(identityId, "season2").join());

        Collection<MCPass> passes = db.getPasses(identityId).join();
        assertEquals(1, passes.size());
        MCPass pass = passes.iterator().next();
        assertEquals("season1", pass.getMcpassId());
        assertFalse(pass.isActive());
        assertEquals(0, pass.getPoints());
        assertNull(pass.getTimeEnd());
        assertEquals(identityId, pass.getAccount());
    }

    @Test
    @DisplayName("Only one pass can be active at a time")
    void singleActivePass() {
        db.createPass(identityId, "season1").join();
        db.createPass(identityId, "season2").join();
        db.createPass(identityId, "season3").join();

        db.setActivePass(identityId, "season1").join();
        assertEquals("season1", db.getActivePass(identityId).join().orElseThrow().getMcpassId());

        // Switching activates the new pass and deactivates the previous one.
        db.setActivePass(identityId, "season2").join();
        Optional<MCPass> active = db.getActivePass(identityId).join();
        assertEquals("season2", active.orElseThrow().getMcpassId());

        long activeCount = db.getPasses(identityId).join().stream().filter(MCPass::isActive).count();
        assertEquals(1, activeCount);

        db.clearActivePass(identityId).join();
        assertFalse(db.getActivePass(identityId).join().isPresent());
        assertEquals(0, db.getPasses(identityId).join().stream().filter(MCPass::isActive).count());
    }

    @Test
    @DisplayName("Points add atomically and never drop below zero")
    void pointsFlows() {
        db.createPass(identityId, "season1").join();

        db.addPoints(identityId, "season1", 50).join();
        assertEquals(50, db.getPass(identityId, "season1").join().orElseThrow().getPoints());

        db.addPoints(identityId, "season1", -20).join();
        assertEquals(30, db.getPass(identityId, "season1").join().orElseThrow().getPoints());

        // Clamped: cannot go negative.
        db.addPoints(identityId, "season1", -100).join();
        assertEquals(0, db.getPass(identityId, "season1").join().orElseThrow().getPoints());

        db.setPoints(identityId, "season1", 123).join();
        assertEquals(123, db.getPass(identityId, "season1").join().orElseThrow().getPoints());

        db.setPoints(identityId, "season1", -5).join();
        assertEquals(0, db.getPass(identityId, "season1").join().orElseThrow().getPoints());
    }

    @Test
    @DisplayName("Time end sets and clears")
    void timeEndFlows() {
        db.createPass(identityId, "season1").join();
        Instant end = Instant.now().plus(7, ChronoUnit.DAYS).truncatedTo(ChronoUnit.SECONDS);

        db.setTimeEnd(identityId, "season1", end).join();
        assertEquals(end, db.getPass(identityId, "season1").join().orElseThrow().getTimeEnd());

        db.setTimeEnd(identityId, "season1", null).join();
        assertNull(db.getPass(identityId, "season1").join().orElseThrow().getTimeEnd());
    }

    @Test
    @DisplayName("Missing rows resolve to neutral fallbacks")
    void missingRows() {
        assertFalse(db.getPass(identityId, "nope").join().isPresent());
        assertTrue(db.getPasses(identityId).join().isEmpty());
        assertFalse(db.getActivePass(identityId).join().isPresent());
        assertFalse(db.hasPass(identityId, "nope").join());
    }

    @Test
    @DisplayName("Passes are isolated per account")
    void perAccountIsolation() {
        Account other = Account.identity(UUID.randomUUID());
        // The raw DB setActivePass assumes ownership, so create the pass first
        // (the provider layer is what create-then-activates in one call).
        db.createPass(identityId, "season1").join();
        db.setActivePass(identityId, "season1").join();
        db.createPass(other, "season1").join();

        assertTrue(db.getActivePass(identityId).join().isPresent());
        // A different identity that owns the same pass code is unaffected.
        assertFalse(db.getActivePass(other).join().isPresent());
    }

    @Test
    @DisplayName("A player account and an identity with the same UUID own separate passes")
    void accountTypeIsPartOfTheKey() {
        Account player = Account.player(identityId.uuid());
        db.createPass(identityId, "season1").join();
        db.setActivePass(identityId, "season1").join();
        db.createPass(player, "season1").join();

        assertFalse(db.getActivePass(player).join().isPresent());
        assertEquals(player, db.getPass(player, "season1").join().orElseThrow().getAccount());
        assertEquals(1, db.getPasses(player).join().size());
    }
}
