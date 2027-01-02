package io.github.mcbelith.mcpass.bukkit.listeners;

import io.github.mcbelith.mcpass.bukkit.util.Replies;
import io.github.mcbelith.mcpass.common.MCPassProvider;
import io.github.mcengine.mclibs.api.account.Account;
import io.github.mcengine.mclibs.bukkit.scheduler.PlatformScheduler;
import io.github.mcengine.mclibs.common.log.PluginLog;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Checks when right-clicking a pass head activates its pass.
 */
class MCPassListenerTest {

    private final MCPassProvider passes = mock(MCPassProvider.class);
    private final Player player = mock(Player.class);
    private final Account account = Account.player(UUID.randomUUID());
    private final PlayerInventory inventory = mock(PlayerInventory.class);
    private MCPassListener listener;

    @BeforeEach
    void setUp() {
        Plugin plugin = mock(Plugin.class);
        when(plugin.getName()).thenReturn("MCPass");
        when(player.getUniqueId()).thenReturn(account.uuid());
        when(passes.setActivePass(any(), any())).thenReturn(CompletableFuture.completedFuture(null));
        PlatformScheduler scheduler = mock(PlatformScheduler.class);
        when(passes.hasPass(any(), any())).thenReturn(CompletableFuture.completedFuture(false));
        doAnswer(call -> {
            call.<Runnable>getArgument(1).run();
            return null;
        }).when(scheduler).runForEntity(any(), any());
        when(player.getInventory()).thenReturn(inventory);
        when(inventory.addItem(any(ItemStack.class))).thenReturn(new HashMap<>());
        listener = new MCPassListener(plugin, passes, mock(Replies.class), scheduler, mock(PluginLog.class));
    }

    @Test
    @DisplayName("A right-click in the air activates the pass, though Bukkit calls that click cancelled")
    void rightClickAir() throws NoSuchMethodException {
        PlayerInteractEvent event = rightClickAir(headOf("vip"));

        // The server skips a handler that ignores cancelled events.
        assertFalse(event.isCancelled() && MCPassListener.class.getMethod("onInteract", PlayerInteractEvent.class)
            .getAnnotation(EventHandler.class).ignoreCancelled());
        listener.onInteract(event);
        verify(passes).setActivePass(account, "vip");
    }

    @Test
    @DisplayName("A click another plugin refused activates nothing")
    void refusedClick() {
        PlayerInteractEvent event = rightClickAir(headOf("vip"));
        event.setUseItemInHand(Event.Result.DENY);

        listener.onInteract(event);
        verify(passes, never()).setActivePass(any(), any());
    }

    @Test
    @DisplayName("A head bound to another player gives nobody else the pass")
    void boundHead() {
        ItemStack head = headOf("vip");
        when(head.getItemMeta().getPersistentDataContainer().get(argThat(key -> key != null
            && key.getKey().equals("bound_to")), eq(PersistentDataType.STRING)))
            .thenReturn(UUID.randomUUID().toString(), account.uuid().toString());

        listener.onInteract(rightClickAir(head));
        verify(passes, never()).setActivePass(any(), any());
        listener.onInteract(rightClickAir(head));
        verify(passes).setActivePass(account, "vip");
    }

    @Test
    @DisplayName("A key is used up when it gives the pass")
    void keyIsUsed() {
        ItemStack key = headOf("vip");
        when(key.getAmount()).thenReturn(3);

        listener.onInteract(rightClickAir(key));
        verify(key).setAmount(2);
        verify(inventory, never()).addItem(any(ItemStack.class));
    }

    @Test
    @DisplayName("A key comes back to a player who already owns the pass, and when the pass cannot be given")
    void keyComesBack() {
        ItemStack key = headOf("vip");
        when(passes.hasPass(account, "vip")).thenReturn(CompletableFuture.completedFuture(true));
        listener.onInteract(rightClickAir(key));

        when(passes.hasPass(account, "vip")).thenReturn(CompletableFuture.completedFuture(false));
        when(passes.setActivePass(any(), any()))
            .thenReturn(CompletableFuture.failedFuture(new IllegalStateException("down")));
        listener.onInteract(rightClickAir(key));

        verify(inventory, times(2)).addItem(any(ItemStack.class));
    }

    private PlayerInteractEvent rightClickAir(ItemStack item) {
        return new PlayerInteractEvent(player, Action.RIGHT_CLICK_AIR, item, null, null, EquipmentSlot.HAND);
    }

    private static ItemStack headOf(String passId) {
        ItemStack head = mock(ItemStack.class, RETURNS_DEEP_STUBS);
        when(head.getType()).thenReturn(Material.PLAYER_HEAD);
        when(head.hasItemMeta()).thenReturn(true);
        when(head.getItemMeta().getPersistentDataContainer().get(any(), eq(PersistentDataType.STRING)))
            .thenReturn(null);
        when(head.getItemMeta().getPersistentDataContainer().get(argThat(key -> key != null
            && key.getKey().equals("mcpass_id")), eq(PersistentDataType.STRING))).thenReturn(passId);
        return head;
    }
}
