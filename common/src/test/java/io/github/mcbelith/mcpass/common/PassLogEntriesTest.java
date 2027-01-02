package io.github.mcbelith.mcpass.common;

import io.github.mcbelith.mcpass.api.db.IMCPassDB;
import io.github.mcbelith.mcpass.api.db.PassRewardStore;
import io.github.mcbelith.mcpass.api.model.PassSeason;
import io.github.mcbelith.mcpass.api.model.RewardSlot;
import io.github.mcengine.mclibs.api.account.Account;
import io.github.mcengine.mclibs.api.log.LogEntry;
import io.github.mcengine.mclibs.common.log.PluginLog;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Proxy;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** Checks which changes reach the log, and that nothing secret does. */
class PassLogEntriesTest {

    private static final UUID PLAYER = new UUID(0, 1);
    private static final Account OWNER = Account.player(PLAYER);

    private final List<String> written = new ArrayList<>();
    private final IMCPassDB storage = PluginLog.to(this::write).observe(IMCPassDB.class, fake(IMCPassDB.class), PassLogEntries::describe);
    private Object answer;

    @Test
    void changesAreWrittenAndReadsAreNot() {
        storage.createPass(OWNER, "gold");
        storage.setActivePass(OWNER, "gold");
        storage.clearActivePass(OWNER);
        storage.addPoints(OWNER, "gold", 5);
        storage.setPoints(OWNER, "gold", 9);
        storage.setTimeEnd(OWNER, "gold", Instant.EPOCH);
        answer = true;
        storage.compareAndSetLevel(OWNER, "gold", 1, 2);
        answer = false;
        storage.compareAndSetLevel(OWNER, "gold", 1, 2);
        answer = null;
        storage.savePassDefinition("gold", "SECRET");
        storage.savePassItems("gold", 2, "SECRET");
        storage.savePassCurrency("gold", "star", 10, 5);
        storage.renamePass("gold", "Gold VIP");
        storage.getPasses(OWNER);

        assertEquals(String.join("\n",
            "pass.given player {pass=gold, result=done}",
            "pass.activated player {pass=gold, result=done}",
            "pass.deactivated player {result=done}",
            "pass.points_added player {pass=gold, points=5, result=done}",
            "pass.points_set player {pass=gold, points=9, result=done}",
            "pass.end_changed player {pass=gold, ends=1970-01-01T00:00:00Z, result=done}",
            "pass.level_changed player {pass=gold, before=1, after=2, result=done}",
            "pass.level_changed player {pass=gold, before=1, after=2, result=refused}",
            "pass_type.saved {pass=gold, result=done}",
            "pass_type.items_changed {pass=gold, page=2, result=done}",
            "pass_type.price_changed {pass=gold, currency=star, level_cost=10, max_level=5, result=done}",
            "pass_type.renamed {pass=gold, name=Gold VIP, result=done}"), String.join("\n", written));
    }

    @Test
    void rewardsAreWritten() {
        PassRewardStore rewards = PluginLog.to(this::write).observe(PassRewardStore.class, fake(PassRewardStore.class),
            PassLogEntries::describe);
        RewardSlot slot = new RewardSlot(1, 44);
        rewards.saveSeason("gold", new PassSeason(Instant.EPOCH, null, "points:5"));
        rewards.saveCost("gold", slot, "item:dirt:2");
        rewards.saveCost("gold", slot, null);
        answer = true;
        rewards.claimReward(OWNER, "gold", slot);
        rewards.takePoints(OWNER, "gold", 5);
        rewards.collectReward(OWNER, "gold", slot, true);
        rewards.collectReward(OWNER, "gold", slot, false);
        answer = false;
        rewards.claimReward(OWNER, "gold", slot);
        rewards.takePoints(OWNER, "gold", 5);
        answer = null;
        rewards.releaseReward(OWNER, "gold", slot);
        rewards.deletePass("gold");
        rewards.addProgress(OWNER, "gold", Map.of("kill:cow", 1L));
        rewards.getRewards(OWNER, "gold");

        assertEquals(String.join("\n",
            "pass_type.season_changed {pass=gold, starts=1970-01-01T00:00:00Z, cost=points:5, result=done}",
            "pass_type.reward_cost_changed {pass=gold, page=1, number=44, cost=item:dirt:2, result=done}",
            "pass_type.reward_cost_changed {pass=gold, page=1, number=44, result=done}",
            "pass.reward_unlocked player {pass=gold, page=1, number=44, result=done}",
            "pass.points_spent player {pass=gold, points=-5, result=done}",
            "pass.reward_collected player {pass=gold, page=1, number=44, result=done}",
            "pass.reward_kept_for_later player {pass=gold, page=1, number=44, result=done}",
            "pass.reward_unlocked player {pass=gold, page=1, number=44, result=refused}",
            "pass.points_spent player {pass=gold, points=-5, result=refused}",
            "pass.reward_locked player {pass=gold, page=1, number=44, result=done}",
            "pass_type.deleted {pass=gold, result=done}"), String.join("\n", written));
    }

    /** A storage that answers every call with {@link #answer}. */
    private <T> T fake(Class<T> type) {
        return type.cast(Proxy.newProxyInstance(getClass().getClassLoader(), new Class<?>[]{type},
            (proxy, method, arguments) -> method.getReturnType() == CompletableFuture.class
                ? CompletableFuture.completedFuture(answer) : answer));
    }

    private void write(LogEntry entry) {
        String player = PLAYER.equals(entry.playerId()) ? " player" : "";
        written.add(entry.type() + player + " " + entry.attributes());
    }
}
