package io.github.mcbelith.mcpass.bukkit.reward;

import io.github.mcbelith.mcpass.api.model.MCPassDefinition;
import io.github.mcbelith.mcpass.api.model.PassSeason;
import io.github.mcbelith.mcpass.api.model.RewardSlot;
import io.github.mcbelith.mcpass.bukkit.gui.PassHeadResolver;
import io.github.mcbelith.mcpass.common.MCPassProvider;
import io.github.mcbelith.mcpass.common.cache.PassPageMemory;
import io.github.mcbelith.mcpass.common.reward.PassRewards;
import io.github.mcbelith.mcpass.tools.PassOrderPort;
import org.bukkit.Server;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import org.bukkit.plugin.ServicesManager;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** What commands and AI tools answer, and that a mistake changes nothing. */
class PassRewardOrdersTest {

    private static final UUID PLAYER = new UUID(0, 1);

    private final MCPassProvider passes = mock(MCPassProvider.class);
    private final PassOrderPort orders = mock(PassOrderPort.class);
    private final PassHeadResolver heads = new PassHeadResolver();
    private PassRewardOrders rewards;

    @BeforeEach
    void setUp() {
        MCPassDefinition gold = mock(MCPassDefinition.class);
        when(gold.getId()).thenReturn("gold");
        when(gold.getName()).thenReturn("Gold VIP");
        when(passes.getPassDefinition(any())).thenReturn(CompletableFuture.completedFuture(Optional.empty()));
        when(passes.getPassDefinition("gold")).thenReturn(CompletableFuture.completedFuture(Optional.of(gold)));
        when(passes.getPassSeason("gold")).thenReturn(CompletableFuture.completedFuture(PassSeason.OPEN));
        when(passes.savePassSeason(any(), any())).thenReturn(done());
        when(passes.saveRewardCost(any(), any(), any())).thenReturn(done());
        when(passes.deletePass(any())).thenReturn(done());
        when(passes.getPassItemPageCount("gold")).thenReturn(CompletableFuture.completedFuture(0));
        when(passes.getPassItems(any(), anyInt())).thenReturn(CompletableFuture.completedFuture(Optional.empty()));
        when(orders.create(any(), any())).thenReturn(CompletableFuture.completedFuture("Created the pass gold."));
        PassPageMemory pages = new PassPageMemory(0);
        Server server = mock(Server.class);
        when(server.getServicesManager()).thenReturn(mock(ServicesManager.class));
        rewards = new PassRewardOrders(new WantedItems(server, null), passes, orders, new RewardItems(passes, pages), heads,
            pages);
    }

    @Test
    void aPassIsCreatedWithItsSeasonAndCost() {
        String answer = rewards.create(PLAYER, "gold", Map.of("ends", "30d", "cost", "points:5"), false, List.of()).join();
        ArgumentCaptor<PassSeason> season = ArgumentCaptor.forClass(PassSeason.class);
        verify(passes).savePassSeason(eq("gold"), season.capture());
        assertEquals("points:5", season.getValue().cost());
        assertTrue(season.getValue().ends().isAfter(Instant.now().plusSeconds(86_400 * 29)));
        assertTrue(answer.startsWith("Created the pass gold. The pass gold runs from the beginning to 20"), answer);
    }

    @Test
    void aMistakeCreatesNothing() {
        assertTrue(rewards.create(PLAYER, "new", Map.of("ends", "soon"), false, List.of()).join().startsWith("Error: 'soon' is no time."));
        assertTrue(rewards.create(PLAYER, "new", Map.of("cost", "nonsense"), false, List.of()).join().startsWith("Error: 'nonsense'"));
        assertTrue(rewards.create(null, "new", Map.of(), true, List.of()).join().startsWith("Error: Only a player in the game"));
        assertEquals("Error: A reward number is 10 to 16 or 18 to 44.",
            rewards.create(PLAYER, "new", Map.of(), false, List.of("17=diamond")).join());
        verify(orders, never()).create(any(), any());
    }

    @Test
    void oneWrongItemAddsNothing() {
        assertEquals("Error: 'backpack' is no item. Write hand, slot:10, or an item such as diamond:5.",
            rewards.add(PLAYER, "gold", 0, List.of("10=backpack", "backpack"), "free").join());
        assertEquals("Error: Only a player in the game can use the items of an inventory.",
            rewards.add(PLAYER, "gold", 0, List.of("hand"), "").join());
        verify(passes, never()).savePassItems(any(), anyInt(), any());
        verify(passes, never()).saveRewardCost(any(), any(), any());
    }

    @Test
    void costsAreSetForSeveralRewardsOrTakenAway() {
        assertEquals("2 reward(s) on page 3 of the pass gold now cost task:boss:3.",
            rewards.editReward(PLAYER, "GOLD", 3, "10,12", "task:boss:3", "").join());
        verify(passes).saveRewardCost("gold", List.of(new RewardSlot(3, 10), new RewardSlot(3, 12)), "task:boss:3");
        rewards.editReward(PLAYER, "gold", 1, "44", "default", "").join();
        verify(passes).saveRewardCost("gold", List.of(new RewardSlot(1, 44)), null);
        assertTrue(rewards.editReward(PLAYER, "gold", 1, "17", "free", "").join().startsWith("Error: A reward number"));
        assertEquals("Error: MCEconomy is not running, so a reward cannot cost a currency.",
            rewards.editReward(PLAYER, "gold", 1, "10", "currency:star:1", "").join());
        assertEquals("Error: There is no pass silver.", rewards.editReward(PLAYER, "silver", 1, "10", "free", "").join());
    }

    @Test
    void aPassIsReadWithItsTimes() {
        when(passes.getRewards(any(), eq("gold"))).thenReturn(CompletableFuture.completedFuture(new PassRewards("gold",
            new PassSeason(Instant.EPOCH, null, ""), Map.of(), Map.of(), Map.of(), 40, true, true)));
        String answer = rewards.read(PLAYER, "gold", 1).join();
        assertTrue(answer.startsWith("Pass gold, shown as Gold VIP.\nIt runs from 1970-01-01 "), answer);
        assertTrue(answer.endsWith(" to no end (open now).\nYou own it with 40 points, and it is your active pass.\n"
            + "Rewards on page 1 of 1: none."), answer);
    }

    @Test
    void aDeletedPassIsForgotten() {
        heads.put("gold", "");
        assertEquals("Deleted the pass gold with its rewards, for everybody who had it.", rewards.delete("gold").join());
        assertEquals(List.of(), heads.ids());
    }

    private static CompletableFuture<Void> done() {
        return CompletableFuture.completedFuture(null);
    }
}
