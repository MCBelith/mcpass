package io.github.mcbelith.mcpass.common.db;

import io.github.mcengine.mclibs.api.account.Account;
import io.github.mcbelith.mcpass.api.model.MCPassDefinition;
import io.github.mcbelith.mcpass.common.MCPassProvider;
import io.github.mcbelith.mcpass.common.PassServices;
import io.github.mcbelith.mcpass.common.level.PassEconomy;
import io.github.mcbelith.mcpass.common.reward.RewardHands;
import io.github.mcengine.mclibs.common.log.PluginLog;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.util.UUID;
import java.util.concurrent.CompletionException;

import static org.mockito.Mockito.mock;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Pass levels through the SQLite backend: the per-pass currency, the
 * compare-and-set a level purchase claims its level with, and the
 * reserved-currency refusal.
 */
class SQLitePassLevelTest {

    @TempDir
    Path tempDir;

    private SQLiteDB db;

    @BeforeEach
    void openDatabase() {
        db = new SQLiteDB(tempDir.resolve("levels.db").toString());
        db.initializeSchema().join();
    }

    @AfterEach
    void closeDatabase() {
        db.shutdown();
    }

    @Test
    @DisplayName("A pass currency is saved without touching the head texture, and cleared")
    void currencyRoundTrip() {
        db.savePassDefinition("season1", "dGV4dHVyZQ==").join();
        MCPassDefinition fresh = db.getPassDefinition("season1").join().orElseThrow();
        assertEquals("", fresh.getCurrency());
        assertFalse(fresh.sellsLevels());

        db.savePassCurrency("season1", "season_star", 25L, 50).join();
        MCPassDefinition priced = db.getPassDefinition("season1").join().orElseThrow();
        assertEquals("season_star", priced.getCurrency());
        assertEquals(25L, priced.getLevelCost());
        assertEquals(50, priced.getMaxLevel());
        assertEquals("dGV4dHVyZQ==", priced.getHeadTexture());
        assertTrue(priced.sellsLevels());

        // Saving the head texture again keeps the currency.
        db.savePassDefinition("season1", "").join();
        assertEquals("season_star", db.getPassDefinition("season1").join().orElseThrow().getCurrency());

        db.savePassCurrency("season1", "", 0L, 0).join();
        assertFalse(db.getPassDefinition("season1").join().orElseThrow().sellsLevels());
    }

    @Test
    @DisplayName("compareAndSetLevel moves a level only from the expected one")
    void compareAndSet() {
        Account account = Account.player(UUID.randomUUID());
        db.createPass(account, "season1").join();
        assertEquals(0, db.getPass(account, "season1").join().orElseThrow().getLevel());

        assertTrue(db.compareAndSetLevel(account, "season1", 0, 1).join());
        assertFalse(db.compareAndSetLevel(account, "season1", 0, 1).join(), "a second claim of level 1 loses");
        assertTrue(db.compareAndSetLevel(account, "season1", 1, 2).join());
        assertEquals(2, db.getPass(account, "season1").join().orElseThrow().getLevel());
        assertFalse(db.compareAndSetLevel(Account.player(UUID.randomUUID()), "season1", 2, 3).join(),
            "another account's pass is untouched");
    }

    @Test
    @DisplayName("The provider refuses the base coins and credit, and bad prices")
    void providerRefusesReserved() {
        MCPassProvider provider = new PassServices(db, db.rewards(), mock(PassEconomy.class), mock(RewardHands.class),
            PluginLog.to(entry -> { }), "free").provider();
        db.savePassDefinition("season1", "").join();
        for (String reserved : new String[] {"coin", "Copper", "silver", "GOLD", "credit"}) {
            CompletionException error = assertThrows(CompletionException.class,
                () -> provider.savePassCurrency("season1", reserved, 10L, 10).join(), reserved);
            assertInstanceOf(IllegalArgumentException.class, error.getCause());
        }
        assertThrows(CompletionException.class, () -> provider.savePassCurrency("season1", "star", 0L, 10).join());
        assertThrows(CompletionException.class, () -> provider.savePassCurrency("season1", "bad code", 5L, 10).join());

        provider.savePassCurrency("SEASON1", "Star", 5L, 10).join();
        assertEquals("star", db.getPassDefinition("season1").join().orElseThrow().getCurrency());
    }
}
