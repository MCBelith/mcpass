package io.github.mcbelith.mcpass.common;

import io.github.mcengine.mclibs.api.account.Account;
import io.github.mcbelith.mcpass.common.db.SQLiteDB;
import io.github.mcbelith.mcpass.common.level.PassEconomy;
import io.github.mcbelith.mcpass.common.reward.RewardHands;
import io.github.mcengine.mclibs.common.log.PluginLog;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.Locale;
import java.util.UUID;
import java.util.concurrent.CompletionException;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;

/**
 * Tests the {@link MCPassProvider} API over a real SQLite backend: pass code
 * lowercasing and the create-then-activate flow.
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
        db.rewards().initializeRewards().join();
        provider = new PassServices(db, db.rewards(), mock(PassEconomy.class), mock(RewardHands.class),
            PluginLog.to(entry -> { }), "free").provider();
        owner = Account.player(UUID.randomUUID());
    }

    @AfterEach
    void tearDown() {
        db.shutdown();
    }

    @Test
    @DisplayName("The provider refuses a missing collaborator")
    void needsCollaborators() {
        assertThrows(NullPointerException.class, () -> new MCPassProvider(db, null, null, null, null, null));
    }

    @Test
    @DisplayName("The provider stays an API file: no work in it")
    void apiFileOnly() throws IOException {
        String source = Files.readString(
            Path.of("src/main/java/io/github/mcbelith/mcpass/common/MCPassProvider.java"));
        for (String forbidden : new String[] {"for (", "while (", ".stream()", "synchronized", "new Thread"}) {
            assertFalse(source.contains(forbidden), forbidden);
        }
        assertFalse(Pattern.compile("static [^;(]*\\binstance\\b").matcher(source).find(), "static instance");
    }

    @Test
    @DisplayName("Pass codes are stored lower-cased")
    void codesLowercased() {
        provider.createPass(owner, "Season1").join();
        assertTrue(provider.hasPass(owner, "SEASON1").join());
        assertEquals("season1", provider.getPasses(owner).join().iterator().next().getMcpassId());
    }

    @Test
    @DisplayName("setActivePass creates the pass and activates it")
    void setActivePassFlow() {
        provider.setActivePass(owner, "Season1").join();

        assertEquals("season1", provider.getActivePass(owner).join().orElseThrow().getMcpassId());

        provider.setActivePass(owner, "season2").join();
        assertEquals("season2", provider.getActivePass(owner).join().orElseThrow().getMcpassId());
        assertEquals(1, provider.getPasses(owner).join().stream().filter(p -> p.isActive()).count());

        provider.clearActivePass(owner).join();
        assertFalse(provider.getActivePass(owner).join().isPresent());
    }

    @Test
    @DisplayName("An ended pass is not activated, and the active pass stays")
    void endedPass() {
        provider.setActivePass(owner, "season2").join();
        provider.createPass(owner, "season1").join();
        provider.setTimeEnd(owner, "season1", Instant.now().minusSeconds(1)).join();

        CompletionException refused = assertThrows(CompletionException.class,
            () -> provider.setActivePass(owner, "season1").join());
        assertInstanceOf(PassEndedException.class, refused.getCause());
        assertEquals("season2", provider.getActivePass(owner).join().orElseThrow().getMcpassId());
    }

    @Test
    @DisplayName("Points flow through the provider")
    void pointsFlow() {
        provider.setActivePass(owner, "season1").join();
        provider.addPoints(owner, "season1", 40).join();
        provider.addPoints(owner, "season1", -10).join();
        assertEquals(30, provider.getPass(owner, "season1").join().orElseThrow().getPoints());
    }

    @Test
    @DisplayName("Pass codes are lower-cased the same way in every language")
    void codesIgnoreTheServerLanguage() {
        Locale before = Locale.getDefault();
        Locale.setDefault(Locale.of("tr"));
        try {
            provider.createPass(owner, "VIP").join();
        } finally {
            Locale.setDefault(before);
        }
        assertTrue(provider.hasPass(owner, "vip").join());
    }
}
