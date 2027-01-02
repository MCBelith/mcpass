package io.github.mcbelith.mcpass.bukkit.reward;

import io.github.mcbelith.mcpass.api.model.RewardSlot;
import io.github.mcbelith.mcpass.common.reward.RewardHands.Given;
import io.github.mcengine.mclibs.api.account.Account;
import io.github.mcengine.mclibs.bukkit.scheduler.PlatformScheduler;
import org.bukkit.Material;
import org.bukkit.Server;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.MockedConstruction;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockConstruction;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Taking items from an inventory and giving a reward. */
class PlayerRewardHandsTest {

    private static final UUID PLAYER = new UUID(0, 1);
    private static final Account ACCOUNT = Account.player(PLAYER);

    private final ItemStack[] slots = new ItemStack[36];
    private final ItemStack reward = mock(ItemStack.class);
    private final PlayerInventory inventory = mock(PlayerInventory.class);
    private final Server server = mock(Server.class);
    private PlayerRewardHands hands;

    @BeforeEach
    void setUp() {
        Player player = mock(Player.class);
        when(server.getPlayer(PLAYER)).thenReturn(player);
        when(player.isOnline()).thenReturn(true);
        when(player.getInventory()).thenReturn(inventory);
        when(inventory.getStorageContents()).thenReturn(slots);
        doAnswer(call -> slots[(int) call.getArgument(0)] = call.getArgument(1)).when(inventory).setItem(anyInt(), any());
        PlatformScheduler scheduler = mock(PlatformScheduler.class);
        doAnswer(call -> {
            call.<Runnable>getArgument(1).run();
            return null;
        }).when(scheduler).runForEntity(any(), any(), any());
        hands = new PlayerRewardHands(server, scheduler,
            (pass, page) -> CompletableFuture.completedFuture(Map.of(44, reward)));
    }

    @Test
    void allItemsAreTakenOrNone() {
        slots[3] = stack(Material.IRON_INGOT, 20);
        slots[9] = stack(Material.IRON_INGOT, 5);
        slots[10] = stack(Material.GOLD_BLOCK, 29);
        Map<String, Integer> price = Map.of("iron_ingot", 22, "gold_block", 30);
        try (MockedConstruction<ItemStack> samples = mockConstruction(ItemStack.class,
                (sample, made) -> when(sample.getType()).thenReturn((Material) made.arguments().getFirst()))) {
            assertFalse(hands.take(ACCOUNT, price).join());
            verify(inventory, never()).setItem(anyInt(), any());

            slots[10] = stack(Material.GOLD_BLOCK, 31);
            assertTrue(hands.take(ACCOUNT, price).join());
        }
        assertNull(slots[3]);
        assertEquals(3, slots[9].getAmount());
        assertEquals(1, slots[10].getAmount());
    }

    @Test
    void aFullInventoryOrAPlayerWhoLeftGetsNothing() {
        RewardSlot slot = new RewardSlot(1, 44);
        when(inventory.firstEmpty()).thenReturn(-1);
        assertEquals(Given.NO_ROOM, hands.give(ACCOUNT, "gold", slot).join());
        verify(inventory, never()).addItem(any(ItemStack.class));
        when(inventory.firstEmpty()).thenReturn(4);
        assertEquals(Given.YES, hands.give(ACCOUNT, "gold", slot).join());
        verify(inventory).addItem(reward);
        when(server.getPlayer(PLAYER)).thenReturn(null);
        assertEquals(Given.NOT_ONLINE, hands.give(ACCOUNT, "gold", slot).join());
        assertFalse(hands.take(ACCOUNT, Map.of("dirt", 1)).join());
    }

    @Test
    void aRewardIsOnlyWhereAnItemIs() {
        assertTrue(hands.exists("gold", new RewardSlot(1, 44)).join());
        assertFalse(hands.exists("gold", new RewardSlot(1, 10)).join());
    }

    /** A plain stack. A real one needs a running server. */
    private static ItemStack stack(Material material, int amount) {
        ItemStack stack = mock(ItemStack.class);
        when(stack.getAmount()).thenReturn(amount);
        when(stack.isSimilar(any())).thenAnswer(call -> call.<ItemStack>getArgument(0).getType() == material);
        when(stack.clone()).thenAnswer(call -> {
            ItemStack copy = mock(ItemStack.class);
            doAnswer(set -> when(copy.getAmount()).thenReturn(set.getArgument(0))).when(copy).setAmount(anyInt());
            return copy;
        });
        return stack;
    }
}
