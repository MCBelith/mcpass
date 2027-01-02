package io.github.mcbelith.mcpass.common.db;

import io.github.mcbelith.mcpass.api.db.PassRewardStore;
import io.github.mcbelith.mcpass.api.model.PassSeason;
import io.github.mcbelith.mcpass.api.model.RewardSlot;
import io.github.mcengine.mclibs.api.account.Account;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** What the SQL storage keeps about rewards. */
class PassRewardStoreTest {

    private static final Account OWNER = Account.player(new UUID(0, 1));
    private static final Account OTHER = Account.player(new UUID(0, 2));
    private static final RewardSlot FIRST = new RewardSlot(1, 10);
    private static final RewardSlot LAST = new RewardSlot(3, 44);

    @TempDir
    Path folder;

    private AbstractSqlDB db;
    private PassRewardStore rewards;

    @BeforeEach
    void open() {
        db = new SQLiteDB(folder.resolve("rewards.db").toString());
        rewards = db.rewards();
        db.initializeSchema().join();
        rewards.initializeRewards().join();
        rewards.initializeRewards().join(); // every start
        db.savePassDefinition("gold", "").join();
        db.createPass(OWNER, "gold").join();
    }

    @AfterEach
    void close() {
        db.shutdown();
    }

    @Test
    void seasonsAndCostsAreReplaced() {
        assertEquals(Optional.empty(), rewards.getSeason("gold").join());
        rewards.saveSeason("gold", new PassSeason(Instant.ofEpochMilli(5), null, "points:1")).join();
        PassSeason changed = new PassSeason(null, Instant.ofEpochMilli(9), "");
        rewards.saveSeason("gold", changed).join();
        assertEquals(Optional.of(changed), rewards.getSeason("gold").join());

        rewards.saveCost("gold", LAST, "points:3").join();
        rewards.saveCost("gold", FIRST, "points:1").join();
        rewards.saveCost("gold", FIRST, "points:2").join();
        assertEquals(Map.of(FIRST, "points:2", LAST, "points:3"), rewards.getCosts("gold").join());
        rewards.saveCost("gold", FIRST, null).join();
        assertEquals(Map.of(LAST, "points:3"), rewards.getCosts("gold").join());
    }

    @Test
    void aRewardIsClaimedOnceAlsoAtTheSameMoment() {
        long won = IntStream.range(0, 8).mapToObj(i -> rewards.claimReward(OWNER, "gold", LAST)).toList().stream()
            .filter(claim -> claim.join()).count();
        assertEquals(1, won);
        assertEquals(Map.of(LAST, false), rewards.getRewards(OWNER, "gold").join());
        assertEquals(Map.of(), rewards.getRewards(OTHER, "gold").join());

        assertTrue(rewards.collectReward(OWNER, "gold", LAST, true).join());
        assertFalse(rewards.collectReward(OWNER, "gold", LAST, true).join());
        assertEquals(Map.of(LAST, true), rewards.getRewards(OWNER, "gold").join());

        rewards.releaseReward(OWNER, "gold", LAST).join();
        assertTrue(rewards.claimReward(OWNER, "gold", LAST).join());
    }

    @Test
    void pointsAreTakenOnlyWhenThereAreEnough() {
        db.addPoints(OWNER, "gold", 10).join();
        assertFalse(rewards.takePoints(OWNER, "gold", 11).join());
        assertTrue(rewards.takePoints(OWNER, "gold", 10).join());
        assertFalse(rewards.takePoints(OWNER, "gold", 1).join());
        assertEquals(0, db.getPass(OWNER, "gold").join().orElseThrow().getPoints());
    }

    @Test
    void progressAddsUp() {
        rewards.addProgress(OWNER, "gold", Map.of("kill:cow", 2L, "walk_chunks", 1L)).join();
        rewards.addProgress(OWNER, "gold", Map.of("kill:cow", 3L)).join();
        assertEquals(Map.of("kill:cow", 5L, "walk_chunks", 1L), rewards.getProgress(OWNER, "gold").join());
    }

    @Test
    void deletingAPassLeavesOthersAlone() {
        for (String pass : new String[] {"gold", "silver"}) {
            db.savePassDefinition(pass, "").join();
            db.createPass(OWNER, pass).join();
            db.savePassItems(pass, 1, "abc").join();
            rewards.saveSeason(pass, PassSeason.OPEN).join();
            rewards.saveCost(pass, FIRST, "points:1").join();
            rewards.claimReward(OWNER, pass, FIRST).join();
            rewards.addProgress(OWNER, pass, Map.of("kill:cow", 1L)).join();
        }
        rewards.deletePass("gold").join();
        assertEquals(0, left("gold"));
        assertEquals(7, left("silver"));
    }

    private long left(String pass) {
        return Stream.of(db.getPassDefinition(pass).join().isPresent(), db.hasPass(OWNER, pass).join(),
            db.getPassItems(pass, 1).join().isPresent(), rewards.getSeason(pass).join().isPresent(),
            !rewards.getCosts(pass).join().isEmpty(), !rewards.getRewards(OWNER, pass).join().isEmpty(),
            !rewards.getProgress(OWNER, pass).join().isEmpty()).filter(there -> there).count();
    }
}
