package io.github.mcbelith.mcpass.common.reward;

import io.github.mcbelith.mcpass.api.model.PassSeason;
import io.github.mcbelith.mcpass.api.model.RewardSlot;
import io.github.mcbelith.mcpass.common.MCPassProvider;
import io.github.mcbelith.mcpass.common.PassEndedException;
import io.github.mcbelith.mcpass.common.PassServices;
import io.github.mcbelith.mcpass.common.db.SQLiteDB;
import io.github.mcbelith.mcpass.common.level.PassEconomy;
import io.github.mcbelith.mcpass.common.reward.RewardResult.Status;
import io.github.mcengine.mclibs.api.account.Account;
import io.github.mcengine.mclibs.common.log.PluginLog;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Paying for rewards, on a real database with a wallet and an inventory in memory. */
class PassRewardServiceTest {

    private static final Account PLAYER = Account.player(new UUID(0, 1));
    private static final RewardSlot SLOT = new RewardSlot(1, 44);

    @TempDir
    Path folder;

    private final Map<String, Long> wallet = new HashMap<>();
    private final Map<String, Integer> inventory = new HashMap<>();
    private final List<RewardSlot> given = new ArrayList<>();
    private final List<String> written = new ArrayList<>();
    private RewardHands.Given room = RewardHands.Given.YES;

    private SQLiteDB db;
    private PassServices services;
    private MCPassProvider passes;

    @BeforeEach
    void open() {
        db = new SQLiteDB(folder.resolve("rewards.db").toString());
        db.initializeSchema().join();
        db.rewards().initializeRewards().join();
        services = new PassServices(db, db.rewards(), new Wallet(), new Hands(),
            PluginLog.to(entry -> written.add(entry.type() + " " + entry.attributes())), "points:5");
        passes = services.provider();
        passes.savePassDefinition("gold", "").join();
        passes.setActivePass(PLAYER, "gold").join();
        services.tracker().track(PLAYER).join();
    }

    @AfterEach
    void close() {
        services.close();
        db.shutdown();
    }

    @Test
    void everythingIsPaidOnce() {
        cost("points:100 currency:star:5 currency:coin:2 item:iron_ingot:22 item:gold_block:30");
        passes.addPoints(PLAYER, "gold", 150).join();
        wallet.putAll(Map.of("star", 6L, "coin", 2L));
        inventory.putAll(Map.of("iron_ingot", 30, "gold_block", 30));

        assertEquals(Status.COLLECTED, unlock());
        assertEquals(Status.ALREADY_COLLECTED, unlock());
        assertEquals(List.of(SLOT), given);
        assertEquals(50, points());
        assertEquals(Map.of("star", 1L, "coin", 0L), wallet);
        assertEquals(Map.of("iron_ingot", 8, "gold_block", 0), inventory);
        assertEquals(List.of("pass.reward_taken {pass=gold, page=1, number=44, result=done}",
            "pass.reward_taken {pass=gold, page=1, number=44, result=refused, reason=already_collected}"), written);
    }

    @Test
    void whatWasTakenGoesBackWhenTheRestIsMissing() {
        cost("points:100 currency:star:5 item:iron_ingot:22");
        assertEquals("Your pass has too few points. You need: 100", passes.unlockReward(PLAYER, "gold", SLOT).join().text());
        passes.addPoints(PLAYER, "gold", 100).join();
        assertEquals(Status.NOT_ENOUGH_MONEY, unlock());
        wallet.put("star", 5L);
        inventory.put("iron_ingot", 21);
        assertEquals("You need these items in your inventory: 22x iron ingot",
            passes.unlockReward(PLAYER, "gold", SLOT).join().text());

        assertEquals(100, points());
        assertEquals(5L, wallet.get("star"));
        assertEquals(21, inventory.get("iron_ingot"));
        assertTrue(rewards().unlocked().isEmpty());
        inventory.put("iron_ingot", 22);
        assertEquals(Status.COLLECTED, unlock());
    }

    @Test
    void aPaidRewardWaitsForRoom() {
        cost("points:1");
        passes.addPoints(PLAYER, "gold", 1).join();
        room = RewardHands.Given.NO_ROOM;
        assertEquals(Status.UNLOCKED, unlock());
        assertEquals(Map.of(SLOT, false), rewards().unlocked());
        room = RewardHands.Given.YES;
        passes.clearActivePass(PLAYER).join(); // it is paid, so nothing else counts any more
        assertEquals(Status.COLLECTED, unlock());
    }

    @Test
    void actionsCountForTheActivePass() {
        cost("kill:zombie:3 task:boss:1");
        passes.countTask(PLAYER, TaskType.KILL, "zombie", 2);
        passes.countTask(PLAYER, TaskType.KILL, "cow", 9);
        assertEquals("You still have to do this: kill zombie 2/3, task boss 0/1",
            passes.unlockReward(PLAYER, "gold", SLOT).join().text());
        assertEquals(Map.of("kill:zombie", 2L), rewards().progress());

        passes.savePassDefinition("silver", "").join();
        passes.setActivePass(PLAYER, "silver").join();
        passes.countTask(PLAYER, TaskType.KILL, "zombie", 1);
        passes.setActivePass(PLAYER, "gold").join();
        passes.countTask(PLAYER, TaskType.TASK, "Boss", 1);
        assertEquals(Status.TASKS_MISSING, unlock());
        passes.countTask(PLAYER, TaskType.KILL, "zombie", 1);
        services.tracker().unload(PLAYER).join();
        passes.countTask(PLAYER, TaskType.KILL, "zombie", 1);
        assertEquals(Map.of("kill:zombie", 3L, "task:boss", 1L), rewards().progress());
        assertEquals(Status.COLLECTED, unlock());
    }

    @Test
    void aPassHasToBeOwnedActiveAndRunning() {
        cost("free");
        assertEquals(Status.NOT_OWNED, passes.unlockReward(Account.player(new UUID(0, 9)), "gold", SLOT).join().status());
        assertEquals(Status.NO_REWARD, passes.unlockReward(PLAYER, "gold", new RewardSlot(9, 10)).join().status());
        passes.savePassSeason("gold", new PassSeason(Instant.now().plusSeconds(60), null, "")).join();
        assertEquals(Status.NOT_STARTED, unlock());
        passes.savePassSeason("gold", new PassSeason(null, Instant.now().minusSeconds(60), "")).join();
        assertEquals(Status.ENDED, unlock());
        assertInstanceOf(PassEndedException.class,
            assertThrows(CompletionException.class, () -> passes.setActivePass(PLAYER, "gold").join()).getCause());
        passes.savePassSeason("gold", PassSeason.OPEN).join();
        passes.clearActivePass(PLAYER).join();
        assertEquals(Status.NOT_ACTIVE, unlock());
    }

    @Test
    void aRewardWithoutACostUsesTheCostOfThePass() {
        assertEquals("points:5", rewards().cost(SLOT).toString());
        passes.savePassSeason("gold", new PassSeason(null, null, "points:7")).join();
        assertEquals("points:7", rewards().cost(SLOT).toString());
        cost("free");
        assertTrue(rewards().cost(SLOT).isFree());
        passes.saveRewardCost("gold", List.of(SLOT), null).join();
        assertEquals("points:7", rewards().cost(SLOT).toString());
    }

    @Test
    void mistakesAreRefusedAndADeletedPassIsGone() {
        refused(() -> passes.saveRewardCost("gold", List.of(SLOT), "nonsense").join());
        refused(() -> passes.saveRewardCost("nobody", List.of(SLOT), "free").join());
        refused(() -> passes.savePassSeason("gold", new PassSeason(Instant.EPOCH, Instant.EPOCH, "")).join());
        refused(() -> passes.deletePass("nobody").join());
        cost("kill:zombie:3");
        passes.countTask(PLAYER, TaskType.KILL, "zombie", 2);
        passes.deletePass("GOLD").join();
        assertFalse(passes.hasPass(PLAYER, "gold").join());
        assertTrue(rewards().progress().isEmpty());
    }

    private static void refused(Runnable work) {
        assertInstanceOf(IllegalArgumentException.class, assertThrows(CompletionException.class, work::run).getCause());
    }

    private void cost(String cost) {
        passes.saveRewardCost("gold", List.of(SLOT), cost).join();
    }

    private Status unlock() {
        return passes.unlockReward(PLAYER, "gold", SLOT).join().status();
    }

    private PassRewards rewards() {
        return passes.getRewards(PLAYER, "gold").join();
    }

    private int points() {
        return passes.getPass(PLAYER, "gold").join().orElseThrow().getPoints();
    }

    private final class Hands implements RewardHands {

        @Override
        public CompletableFuture<Boolean> exists(String passId, RewardSlot slot) {
            return CompletableFuture.completedFuture(slot.equals(SLOT));
        }

        @Override
        public CompletableFuture<Boolean> take(Account account, Map<String, Integer> items) {
            boolean enough = items.entrySet().stream().allMatch(item -> inventory.getOrDefault(item.getKey(), 0) >= item.getValue());
            if (enough) {
                items.forEach((item, amount) -> inventory.merge(item, -amount, Integer::sum));
            }
            return CompletableFuture.completedFuture(enough);
        }

        @Override
        public CompletableFuture<Given> give(Account account, String passId, RewardSlot slot) {
            if (room == Given.YES) {
                given.add(slot);
            }
            return CompletableFuture.completedFuture(room);
        }
    }

    private final class Wallet implements PassEconomy {

        @Override
        public boolean isAvailable() {
            return true;
        }

        @Override
        public boolean hasCurrency(String code) {
            return wallet.containsKey(code);
        }

        @Override
        public CompletableFuture<Void> withdraw(Account account, String currency, long amount, String type, String id) {
            if (wallet.getOrDefault(currency, 0L) < amount) {
                return CompletableFuture.failedFuture(new IllegalStateException("Insufficient funds"));
            }
            wallet.merge(currency, -amount, Long::sum);
            return CompletableFuture.completedFuture(null);
        }

        @Override
        public CompletableFuture<Void> deposit(Account account, String currency, long amount, String type, String id) {
            wallet.merge(currency, amount, Long::sum);
            return CompletableFuture.completedFuture(null);
        }
    }
}
