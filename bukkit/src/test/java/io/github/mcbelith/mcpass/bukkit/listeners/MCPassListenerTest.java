package io.github.mcbelith.mcpass.bukkit.listeners;

import io.github.mcbelith.mcpass.bukkit.util.Replies;
import io.github.mcbelith.mcpass.common.MCPassProvider;
import io.github.mcengine.mclibs.api.account.Account;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.UUID;
import java.util.concurrent.CompletableFuture;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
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
    private MCPassListener listener;

    @BeforeEach
    void setUp() {
        Plugin plugin = mock(Plugin.class);
        when(plugin.getName()).thenReturn("MCPass");
        when(player.getUniqueId()).thenReturn(account.uuid());
        when(passes.setActivePass(any(), any())).thenReturn(CompletableFuture.completedFuture(null));
        listener = new MCPassListener(plugin, passes, mock(Replies.class));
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
