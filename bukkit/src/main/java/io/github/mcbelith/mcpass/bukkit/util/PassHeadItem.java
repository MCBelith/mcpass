package io.github.mcbelith.mcpass.bukkit.util;

import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;

import java.util.List;
import java.util.Optional;

/**
 * Builds and recognizes the in-game item that activates a pass.
 *
 * <p>A pass is activated with a specific item — a {@link Material#PLAYER_HEAD}
 * tagged in its persistent data container with the pass code it activates.
 * Right-clicking the head activates that pass for the player's active identity
 * (see {@code MCPassListener}). Keeping the tag in the PDC means the item is
 * self-describing and survives being dropped, stored, or traded.</p>
 */
public final class PassHeadItem {

    /**
     * PDC key name under which the pass code is stored on the head.
     */
    private static final String PASS_ID_KEY = "pass_id";

    private PassHeadItem() {
    }

    /**
     * Returns the namespaced key used to tag a pass head, scoped to the plugin.
     * @param plugin The owning plugin.
     * @return The namespaced key.
     */
    private static NamespacedKey passIdKey(Plugin plugin) {
        return new NamespacedKey(plugin, PASS_ID_KEY);
    }

    /**
     * Creates a Player Head that activates the given pass when right-clicked.
     * @param plugin The owning plugin (for the PDC namespace).
     * @param passId The pass code the head activates.
     * @param displayName The item display name shown to players.
     * @return The tagged Player Head item.
     */
    public static ItemStack create(Plugin plugin, String passId, String displayName) {
        ItemStack head = new ItemStack(Material.PLAYER_HEAD);
        ItemMeta meta = head.getItemMeta();
        if (meta != null) {
            meta.setDisplayName(displayName);
            meta.setLore(List.of(
                "§7Right-click to activate this pass",
                "§8Pass: §f" + passId));
            meta.getPersistentDataContainer().set(passIdKey(plugin), PersistentDataType.STRING, passId);
            head.setItemMeta(meta);
        }
        return head;
    }

    /**
     * Reads the pass code a head activates, if the item is a tagged pass head.
     * @param plugin The owning plugin (for the PDC namespace).
     * @param item The item to inspect, possibly null.
     * @return The pass code, or empty when the item is not a pass head.
     */
    public static Optional<String> readPassId(Plugin plugin, ItemStack item) {
        if (item == null || item.getType() != Material.PLAYER_HEAD || !item.hasItemMeta()) {
            return Optional.empty();
        }
        ItemMeta meta = item.getItemMeta();
        if (meta == null) {
            return Optional.empty();
        }
        PersistentDataContainer pdc = meta.getPersistentDataContainer();
        String passId = pdc.get(passIdKey(plugin), PersistentDataType.STRING);
        return Optional.ofNullable(passId);
    }

    /**
     * Reports whether the given item is a pass activation head.
     * @param plugin The owning plugin (for the PDC namespace).
     * @param item The item to inspect, possibly null.
     * @return true when the item activates a pass.
     */
    public static boolean isPassHead(Plugin plugin, ItemStack item) {
        return readPassId(plugin, item).isPresent();
    }
}
