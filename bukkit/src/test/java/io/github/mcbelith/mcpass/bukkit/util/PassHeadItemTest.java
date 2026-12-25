package io.github.mcbelith.mcpass.bukkit.util;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Server;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemFactory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.Plugin;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;

import java.util.HashMap;
import java.util.Map;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Checks that a pass head reaches its player.
 */
class PassHeadItemTest {

    @Test
    @DisplayName("A head that does not fit the inventory drops at the player's feet")
    void fullInventory() {
        Player player = mock(Player.class, RETURNS_DEEP_STUBS);
        World world = player.getWorld();
        Location feet = player.getLocation();
        ItemStack leftOver = mock(ItemStack.class);
        when(player.getInventory().addItem(any(ItemStack[].class))).thenReturn(new HashMap<>(Map.of(0, leftOver)));

        try (MockedStatic<Bukkit> bukkit = mockStatic(Bukkit.class)) {
            bukkit.when(Bukkit::getServer).thenReturn(mock(Server.class, RETURNS_DEEP_STUBS));
            bukkit.when(Bukkit::getItemFactory).thenReturn(mock(ItemFactory.class));
            PassHeadItem.give(mock(Plugin.class), player, "vip", null);
        }
        verify(world).dropItemNaturally(feet, leftOver);
    }
}
