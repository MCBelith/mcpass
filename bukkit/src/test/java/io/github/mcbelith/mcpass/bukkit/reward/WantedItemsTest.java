package io.github.mcbelith.mcpass.bukkit.reward;

import io.github.mcengine.mclibs.bukkit.item.PluginItems;
import io.github.mcengine.mclibs.bukkit.scheduler.PlatformScheduler;
import org.bukkit.Material;
import org.bukkit.Server;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemFactory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.RegisteredServiceProvider;
import org.bukkit.plugin.ServicePriority;
import org.bukkit.plugin.ServicesManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** A reward named in words is the real item of its plugin, and never a copy of one that exists once. */
class WantedItemsTest {

    private static final UUID PLAYER = new UUID(0, 1);

    private final Server server = mock(Server.class);
    private final PlatformScheduler scheduler = mock(PlatformScheduler.class);
    private final PlayerInventory inventory = mock(PlayerInventory.class);
    private final ItemStack backpack = head();
    private final ItemStack used = head();
    private final WantedItems items = new WantedItems(server, scheduler);

    @BeforeEach
    void setUp() {
        Plugin plugin = mock(Plugin.class);
        when(plugin.getName()).thenReturn("MCBackpack");
        ServicesManager services = mock(ServicesManager.class);
        when(server.getServicesManager()).thenReturn(services);
        when(services.getRegistrations(PluginItems.class)).thenReturn(List.of(new RegisteredServiceProvider<>(
            PluginItems.class, new PluginItems() {
                @Override
                public Map<String, String> names() {
                    return Map.of("backpack_27", "a new backpack with 27 slots");
                }

                @Override
                public ItemStack create(String name) {
                    return backpack;
                }

                @Override
                public boolean isUnique(ItemStack item) {
                    return item == used;
                }
            }, ServicePriority.Normal, plugin)));
        Player player = mock(Player.class);
        when(server.getPlayer(PLAYER)).thenReturn(player);
        when(player.getInventory()).thenReturn(inventory);
        doAnswer(call -> {
            call.<Runnable>getArgument(1).run();
            return null;
        }).when(scheduler).runForEntity(any(), any(), any());
    }

    @Test
    void anItemOfAPluginComesFromThePlugin() {
        assertSame(backpack, items.find(null, "mcbackpack:backpack_27:3").join());
        verify(backpack).setAmount(3);
        assertEquals("A stack of mcbackpack:backpack_27 holds 1 to 64.",
            assertThrows(IllegalArgumentException.class, () -> items.find(null, "mcbackpack:backpack_27:65")).getMessage());
        assertEquals("'backpack' is no item. Write hand, slot:10, or an item such as diamond:5. Items of plugins: "
            + "mcbackpack:backpack_27.",
            assertThrows(IllegalArgumentException.class, () -> items.find(null, "backpack")).getMessage());
    }

    @Test
    void anItemWithDataIsReadByTheServer() {
        ItemStack sword = head();
        ItemFactory factory = mock(ItemFactory.class);
        when(server.getItemFactory()).thenReturn(factory);
        when(factory.createItemStack("diamond_sword[enchantments={sharpness:5}]")).thenReturn(sword);
        assertSame(sword, items.find(null, "diamond_sword[enchantments={sharpness:5}]").join());
    }

    @Test
    void anItemOfTheInventoryIsCopiedUnlessItExistsOnce() {
        when(inventory.getItem(0)).thenReturn(backpack);
        assertSame(backpack, items.find(PLAYER, "slot:36").join());
        when(inventory.getItemInMainHand()).thenReturn(used);
        Throwable refused = assertThrows(Exception.class, () -> items.find(PLAYER, "hand").join()).getCause();
        assertTrue(refused.getMessage().endsWith("Use a new one instead: mcbackpack:backpack_27."), refused.getMessage());
        assertEquals("""
            Items of plugins:
            - mcbackpack:backpack_27: a new backpack with 27 slots
            In the inventory of the player:
            - slot:36: 1x player head""", items.describe(PLAYER).join());
    }

    private static ItemStack head() {
        ItemStack item = mock(ItemStack.class);
        when(item.getType()).thenReturn(Material.PLAYER_HEAD);
        when(item.getAmount()).thenReturn(1);
        when(item.getMaxStackSize()).thenReturn(64);
        when(item.clone()).thenReturn(item);
        return item;
    }
}
