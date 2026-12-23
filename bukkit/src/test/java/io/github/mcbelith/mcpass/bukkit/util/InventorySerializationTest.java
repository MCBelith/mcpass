package io.github.mcbelith.mcpass.bukkit.util;

import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * Checks that a page that cannot be written or read is reported, never taken
 * for an empty one.
 */
class InventorySerializationTest {

    @Test
    @DisplayName("A layout keeps its empty slots")
    void roundTrip() {
        assertArrayEquals(new ItemStack[45],
            InventorySerialization.fromBase64(InventorySerialization.toBase64(new ItemStack[45])));
        assertEquals(0, InventorySerialization.fromBase64("").length);
    }

    @Test
    @DisplayName("An item that cannot be written fails the save")
    void unwritableItem() {
        ItemStack item = mock(ItemStack.class);
        when(item.serialize()).thenReturn(Map.of("broken", new Object()));
        assertThrows(RuntimeException.class, () -> InventorySerialization.toBase64(new ItemStack[]{item}));
    }

    @Test
    @DisplayName("A stored page that cannot be read fails the read")
    void unreadablePage() {
        assertThrows(RuntimeException.class, () -> InventorySerialization.fromBase64("bm90IGEgcGFnZQ=="));
        assertThrows(RuntimeException.class, () -> InventorySerialization.fromBase64("not base64!"));
    }
}
