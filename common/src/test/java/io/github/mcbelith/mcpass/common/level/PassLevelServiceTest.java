package io.github.mcbelith.mcpass.common.level;

import io.github.mcengine.mclibs.api.account.Account;
import io.github.mcbelith.mcpass.api.db.IMCPassDB;
import io.github.mcbelith.mcpass.common.MCPassProvider;
import io.github.mcbelith.mcpass.common.PassServices;
import io.github.mcbelith.mcpass.common.db.SQLiteDB;
import io.github.mcbelith.mcpass.common.reward.RewardHands;
import io.github.mcengine.mclibs.common.log.PluginLog;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.AdditionalAnswers.delegatesTo;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;

/**
 * Buying pass levels against a real SQLite backend and an in-memory economy.
 */
class PassLevelServiceTest {

    @TempDir
    Path tempDir;

    private SQLiteDB db;
    private MCPassProvider provider;
    private FakeEconomy economy;
    private PassLevelService service;
    private Account account;

    @BeforeEach
    void setUp() {
        db = new SQLiteDB(tempDir.resolve("levels.db").toString());
        db.initializeSchema().join();
        economy = new FakeEconomy();
        service = new PassLevelService(db, economy, PluginLog.to(entry -> { }));
        db.rewards().initializeRewards().join();
        provider = new PassServices(db, db.rewards(), economy, mock(RewardHands.class), PluginLog.to(entry -> { }), "free").provider();
        account = Account.player(UUID.randomUUID());
        provider.savePassDefinition("season1", "").join();
        provider.setActivePass(account, "season1").join();
    }

    @AfterEach
    void tearDown() {
        db.shutdown();
    }

    @Test
    @DisplayName("Every purchase is written with its result")
    void purchasesAreWritten() {
        List<String> written = new ArrayList<>();
        PassLevelService logged = new PassLevelService(db, economy,
            PluginLog.to(entry -> written.add(entry.type() + " " + entry.attributes())));
        provider.savePassCurrency("season1", "star", 10L, 5).join();
        economy.balances.put("star", 15L);
        logged.buyNextLevel(account).join();
        logged.buyNextLevel(account).join();
        assertEquals(List.of(
            "pass.level_bought {pass=season1, level=1, currency=star, price=10, result=done}",
            "pass.level_bought {pass=season1, level=1, currency=star, price=10, result=refused, reason=payment_failed}"), written);
    }

    @Test
    @DisplayName("A level is bought for the pass's own currency, up to the cap")
    void buysUpToTheCap() {
        provider.savePassCurrency("season1", "star", 10L, 2).join();
        economy.balances.put("star", 25L);

        assertEquals(LevelPurchase.Status.FOR_SALE, service.describe(account).join().status());
        LevelPurchase first = service.buyNextLevel(account).join();
        assertEquals(LevelPurchase.Status.BOUGHT, first.status());
        assertEquals(1, first.level());
        assertEquals(LevelPurchase.Status.BOUGHT, service.buyNextLevel(account).join().status());
        assertEquals(LevelPurchase.Status.MAX_LEVEL, service.buyNextLevel(account).join().status());
        assertEquals(5L, economy.balances.get("star"));
        assertEquals(List.of("star:10:mcpass_level:season1:1", "star:10:mcpass_level:season1:2"), economy.payments);
    }

    @Test
    @DisplayName("A failed payment gives the level back")
    void refundsTheLevel() {
        provider.savePassCurrency("season1", "star", 10L, 5).join();
        economy.balances.put("star", 5L);

        LevelPurchase result = service.buyNextLevel(account).join();
        assertEquals(LevelPurchase.Status.PAYMENT_FAILED, result.status());
        assertEquals(0, provider.getPass(account, "season1").join().orElseThrow().getLevel());
    }

    @Test
    @DisplayName("No pass, no price, no economy, or an unknown currency all stop the purchase")
    void refusals() {
        assertEquals(LevelPurchase.Status.NOT_FOR_SALE, service.buyNextLevel(account).join().status());

        provider.savePassCurrency("season1", "star", 10L, 5).join();
        assertEquals(LevelPurchase.Status.UNKNOWN_CURRENCY, service.buyNextLevel(account).join().status());

        economy.available = false;
        assertEquals(LevelPurchase.Status.ECONOMY_UNAVAILABLE, service.buyNextLevel(account).join().status());
        economy.available = true;

        provider.clearActivePass(account).join();
        assertEquals(LevelPurchase.Status.NO_ACTIVE_PASS, service.buyNextLevel(account).join().status());
        assertTrue(economy.payments.isEmpty());
    }

    @Test
    @DisplayName("A reserved currency stored by an older version is never charged")
    void reservedIsNeverCharged() {
        db.savePassCurrency("season1", "gold", 10L, 5).join();
        economy.balances.put("gold", 100L);
        assertEquals(LevelPurchase.Status.RESERVED_CURRENCY, service.buyNextLevel(account).join().status());
        assertTrue(economy.payments.isEmpty());
    }

    @Test
    @DisplayName("A second purchase while one is running buys and charges nothing")
    void oneAtATime() {
        provider.savePassCurrency("season1", "star", 10L, 5).join();
        economy.balances.put("star", 100L);
        economy.answer = new CompletableFuture<>();

        CompletableFuture<Void> payment = economy.answer;
        CompletableFuture<LevelPurchase> first = service.buyNextLevel(account);
        economy.asked.join();
        economy.answer = null;

        // Built on the unpaid level, the second would leave the pass at level 2 for one price.
        assertEquals(LevelPurchase.Status.CONFLICT, service.buyNextLevel(account).join().status());
        payment.completeExceptionally(new IllegalStateException("Insufficient funds"));
        assertEquals(LevelPurchase.Status.PAYMENT_FAILED, first.join().status());
        assertEquals(0, provider.getPass(account, "season1").join().orElseThrow().getLevel());
        assertTrue(economy.payments.isEmpty());

        assertEquals(LevelPurchase.Status.BOUGHT, service.buyNextLevel(account).join().status());
    }

    @Test
    @DisplayName("A broken economy is not reported as an empty wallet, and gives the level back")
    void brokenEconomy() {
        provider.savePassCurrency("season1", "star", 10L, 5).join();
        economy.balances.put("star", 100L);
        economy.answer = CompletableFuture.failedFuture(
            new CompletionException(new IllegalStateException("query failed", new IOException("gone"))));

        assertEquals(LevelPurchase.Status.FAILED, service.buyNextLevel(account).join().status());
        assertEquals(0, provider.getPass(account, "season1").join().orElseThrow().getLevel());
    }

    @Test
    @DisplayName("An ended pass sells no levels")
    void endedPass() {
        provider.savePassCurrency("season1", "star", 10L, 5).join();
        economy.balances.put("star", 100L);
        provider.setTimeEnd(account, "season1", Instant.now().minusSeconds(1)).join();

        assertEquals(LevelPurchase.Status.ENDED, service.describe(account).join().status());
        assertEquals(LevelPurchase.Status.ENDED, service.buyNextLevel(account).join().status());
        assertTrue(economy.payments.isEmpty());
    }

    @Test
    @DisplayName("A level the storage set without answering is taken back, also when it stays silent for a while")
    void lostAnswer() {
        provider.savePassCurrency("season1", "star", 10L, 5).join();
        economy.balances.put("star", 100L);
        AtomicInteger calls = new AtomicInteger();
        IMCPassDB silent = mock(IMCPassDB.class, delegatesTo(db));
        doAnswer(call -> switch (calls.incrementAndGet()) {
            case 1 -> db.compareAndSetLevel(account, "season1", 0, 1).thenCompose(done -> timeout());
            case 2 -> timeout();
            default -> db.compareAndSetLevel(account, "season1", 1, 0);
        }).when(silent).compareAndSetLevel(any(), any(), anyInt(), anyInt());

        assertEquals(LevelPurchase.Status.FAILED,
            new PassLevelService(silent, economy, PluginLog.to(entry -> { }), 1L).buyNextLevel(account).join().status());
        assertEquals(3, calls.get());
        assertEquals(0, provider.getPass(account, "season1").join().orElseThrow().getLevel());
        assertTrue(economy.payments.isEmpty());
    }

    private static CompletableFuture<Boolean> timeout() {
        return CompletableFuture.failedFuture(new IOException("timed out"));
    }

    @Test
    @DisplayName("Unreadable storage is not reported as an empty wallet")
    void brokenStorage() {
        PassLevelService broken = new PassLevelService(
            new SQLiteDB(tempDir.toString()), economy, PluginLog.to(entry -> { }));
        assertEquals(LevelPurchase.Status.FAILED, broken.buyNextLevel(account).join().status());
    }

    @Test
    @DisplayName("Closing waits for a running purchase and refuses new ones")
    void closeWaits() {
        provider.savePassCurrency("season1", "star", 10L, 5).join();
        economy.balances.put("star", 100L);
        economy.answer = new CompletableFuture<>();
        CompletableFuture<LevelPurchase> running = service.buyNextLevel(account);
        economy.asked.join();
        CompletableFuture.delayedExecutor(200, TimeUnit.MILLISECONDS).execute(() -> economy.answer.complete(null));

        service.close();
        assertTrue(running.isDone());
        assertEquals(LevelPurchase.Status.FAILED, service.buyNextLevel(account).join().status());
    }

    /**
     * An in-memory economy for one account.
     */
    private static final class FakeEconomy implements PassEconomy {
        final Map<String, Long> balances = new HashMap<>();
        final List<String> payments = new ArrayList<>();
        final CompletableFuture<Void> asked = new CompletableFuture<>();
        volatile boolean available = true;
        /** What a payment answers, instead of checking the balance. */
        volatile CompletableFuture<Void> answer;

        @Override
        public boolean isAvailable() {
            return available;
        }

        @Override
        public boolean hasCurrency(String code) {
            return balances.containsKey(code);
        }

        @Override
        public CompletableFuture<Void> withdraw(Account account, String currency, long amount,
                                                String referenceType, String referenceId) {
            // Read before the test is told, which then changes it.
            CompletableFuture<Void> given = answer;
            asked.complete(null);
            if (given != null) {
                return given;
            }
            long balance = balances.getOrDefault(currency, 0L);
            if (balance < amount) {
                return CompletableFuture.failedFuture(new IllegalStateException("Insufficient funds"));
            }
            balances.put(currency, balance - amount);
            payments.add(currency + ":" + amount + ":" + referenceType + ":" + referenceId);
            return CompletableFuture.completedFuture(null);
        }

        @Override
        public CompletableFuture<Void> deposit(Account account, String currency, long amount,
                                               String referenceType, String referenceId) {
            balances.merge(currency, amount, Long::sum);
            return CompletableFuture.completedFuture(null);
        }
    }
}
