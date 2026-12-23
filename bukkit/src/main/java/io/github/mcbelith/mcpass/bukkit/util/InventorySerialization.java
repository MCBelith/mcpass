package io.github.mcbelith.mcpass.bukkit.util;

import org.bukkit.inventory.ItemStack;
import org.bukkit.util.io.BukkitObjectInputStream;
import org.bukkit.util.io.BukkitObjectOutputStream;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.Base64;

/**
 * Turns an item layout into the Base64 text a page is stored as, and back.
 *
 * <p>Every slot is written, empty ones too, so an item keeps its place. A
 * layout that cannot be written or read fails, because an empty page in its
 * place would overwrite the stored items on the next save.</p>
 */
public final class InventorySerialization {

    private InventorySerialization() {
    }

    /**
     * Writes a layout.
     * @param items The items, null for an empty slot.
     * @return The Base64 text.
     * @throws IllegalStateException When an item cannot be written.
     */
    public static String toBase64(ItemStack[] items) {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (BukkitObjectOutputStream out = new BukkitObjectOutputStream(bytes)) {
            out.writeInt(items.length);
            for (ItemStack item : items) {
                out.writeObject(item);
            }
        } catch (IOException e) {
            throw new IllegalStateException("The items could not be written", e);
        }
        return Base64.getEncoder().encodeToString(bytes.toByteArray());
    }

    /**
     * Reads a layout.
     * @param data The Base64 text; blank reads as no items.
     * @return The items, null for an empty slot.
     * @throws IllegalStateException When the text is not a readable layout.
     */
    public static ItemStack[] fromBase64(String data) {
        if (data.isBlank()) {
            return new ItemStack[0];
        }
        try (BukkitObjectInputStream in = new BukkitObjectInputStream(
                new ByteArrayInputStream(Base64.getDecoder().decode(data)))) {
            ItemStack[] items = new ItemStack[in.readInt()];
            for (int slot = 0; slot < items.length; slot++) {
                items[slot] = (ItemStack) in.readObject();
            }
            return items;
        } catch (IOException | ClassNotFoundException | IllegalArgumentException e) {
            throw new IllegalStateException("The stored items could not be read", e);
        }
    }
}
