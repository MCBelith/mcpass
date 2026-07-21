package io.github.mcbelith.mcpass.bukkit.util;

import org.bukkit.inventory.ItemStack;
import org.bukkit.util.io.BukkitObjectInputStream;
import org.bukkit.util.io.BukkitObjectOutputStream;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.Base64;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Serializes an item layout to and from a Base64 string for storage in the
 * {@code mcpass_items} table.
 *
 * <p>The array is written slot-for-slot — including {@code null} entries for
 * empty slots — through Bukkit's platform-agnostic
 * {@link BukkitObjectOutputStream}, so an item's exact position in the editor is
 * preserved and the same payload round-trips on SpigotMC, PaperMC, and Folia.
 * Failures never propagate: serialization returns an empty string and
 * deserialization returns an empty array, so a corrupt row can never crash a
 * menu.</p>
 */
public final class InventorySerialization {

    /**
     * Logger for serialization failures.
     */
    private static final Logger LOGGER = Logger.getLogger(InventorySerialization.class.getName());

    private InventorySerialization() {
    }

    /**
     * Serializes an item layout to a Base64 string, preserving each slot.
     * @param items The item layout; {@code null} entries mark empty slots.
     * @return The Base64 payload, or an empty string when serialization fails.
     */
    public static String toBase64(ItemStack[] items) {
        try (ByteArrayOutputStream out = new ByteArrayOutputStream();
             BukkitObjectOutputStream data = new BukkitObjectOutputStream(out)) {
            data.writeInt(items.length);
            for (ItemStack item : items) {
                data.writeObject(item);
            }
            data.flush();
            return Base64.getEncoder().encodeToString(out.toByteArray());
        } catch (IOException e) {
            LOGGER.log(Level.WARNING, "Failed to serialize inventory contents", e);
            return "";
        }
    }

    /**
     * Deserializes a Base64 item layout, restoring each slot.
     * @param data The Base64 payload, possibly null or blank.
     * @return The item layout; empty when the payload is blank or unreadable.
     */
    public static ItemStack[] fromBase64(String data) {
        if (data == null || data.isBlank()) {
            return new ItemStack[0];
        }
        try (ByteArrayInputStream in = new ByteArrayInputStream(Base64.getDecoder().decode(data));
             BukkitObjectInputStream stream = new BukkitObjectInputStream(in)) {
            int length = stream.readInt();
            ItemStack[] items = new ItemStack[length];
            for (int i = 0; i < length; i++) {
                items[i] = (ItemStack) stream.readObject();
            }
            return items;
        } catch (IOException | ClassNotFoundException | IllegalArgumentException e) {
            LOGGER.log(Level.WARNING, "Failed to deserialize inventory contents", e);
            return new ItemStack[0];
        }
    }
}
