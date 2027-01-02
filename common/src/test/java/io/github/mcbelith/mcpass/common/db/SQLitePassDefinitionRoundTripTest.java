package io.github.mcbelith.mcpass.common.db;

import io.github.mcbelith.mcpass.api.model.MCPassDefinition;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.util.Collection;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * End-to-end tests for the {@code mcpass_id} pass definition table and the
 * {@code mcpass_items} editor page table through the SQLite backend, covering
 * the head-texture upsert and the multi-page item round trip the in-game editor
 * relies on.
 */
class SQLitePassDefinitionRoundTripTest {

    @TempDir
    Path tempDir;

    private SQLiteDB db;

    @BeforeEach
    void openDatabase() {
        db = new SQLiteDB(tempDir.resolve("definitions.db").toString());
        db.initializeSchema().join();
    }

    @AfterEach
    void closeDatabase() {
        db.shutdown();
    }

    @Test
    @DisplayName("Definitions upsert their head texture and are listed by id")
    void definitionUpsert() {
        assertTrue(db.getPassDefinition("season1").join().isEmpty());

        db.savePassDefinition("season1", "").join();
        MCPassDefinition created = db.getPassDefinition("season1").join().orElseThrow();
        assertEquals("season1", created.getId());
        assertEquals("", created.getHeadTexture());

        // A second save updates the head texture rather than duplicating the row.
        db.savePassDefinition("season1", "dGV4dHVyZQ==").join();
        db.savePassDefinition("season2", "").join();

        MCPassDefinition updated = db.getPassDefinition("season1").join().orElseThrow();
        assertEquals("dGV4dHVyZQ==", updated.getHeadTexture());

        Collection<MCPassDefinition> all = db.getPassDefinitions().join();
        assertEquals(2, all.size());
        List<String> ids = all.stream().map(MCPassDefinition::getId).toList();
        assertEquals(List.of("season1", "season2"), ids);
    }

    @Test
    @DisplayName("A rename changes the name only, and a texture save keeps it")
    void rename() {
        db.savePassDefinition("season1", "").join();
        assertEquals("season1", db.getPassDefinition("season1").join().orElseThrow().getName());

        db.renamePass("season1", "Summer").join();
        db.savePassDefinition("season1", "dGV4dHVyZQ==").join();

        MCPassDefinition renamed = db.getPassDefinition("season1").join().orElseThrow();
        assertEquals("season1", renamed.getId());
        assertEquals("Summer", renamed.getName());
    }

    @Test
    @DisplayName("Item pages round trip and upsert per (pass, page)")
    void itemPagesRoundTrip() {
        db.savePassDefinition("season1", "").join();

        assertEquals(0, db.getPassItemPageCount("season1").join());
        assertTrue(db.getPassItems("season1", 1).join().isEmpty());

        db.savePassItems("season1", 1, "page-one").join();
        db.savePassItems("season1", 2, "page-two").join();

        assertEquals("page-one", db.getPassItems("season1", 1).join().orElseThrow());
        assertEquals("page-two", db.getPassItems("season1", 2).join().orElseThrow());
        assertEquals(2, db.getPassItemPageCount("season1").join());

        // Re-saving a page replaces its contents in place.
        db.savePassItems("season1", 1, "page-one-edited").join();
        assertEquals("page-one-edited", db.getPassItems("season1", 1).join().orElseThrow());
        assertEquals(2, db.getPassItemPageCount("season1").join());
    }

    @Test
    @DisplayName("Item pages are isolated per pass id")
    void itemPagesIsolatedPerPass() {
        db.savePassDefinition("season1", "").join();
        db.savePassDefinition("season2", "").join();

        db.savePassItems("season1", 1, "one").join();

        assertFalse(db.getPassItems("season1", 1).join().isEmpty());
        assertTrue(db.getPassItems("season2", 1).join().isEmpty());
        assertEquals(0, db.getPassItemPageCount("season2").join());
    }
}
