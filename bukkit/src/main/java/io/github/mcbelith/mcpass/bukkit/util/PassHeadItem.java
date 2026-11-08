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
 * Right-clicking the head activates that pass for the player's pass account —
 * their active identity with MCIdentity, the player without it (see
 * {@code MCPassListener}). Keeping the tag in the PDC means the item is
 * self-describing and survives being dropped, stored, or traded.</p>
 */
public final class PassHeadItem {

    /**
     * PDC key name under which the pass code is stored on the head.
     */
    private static final String PASS_ID_KEY = "mcpass_id";

    /**
     * PDC key name under which the account type the head activates for is stored.
     */
    private static final String ACCOUNT_TYPE_KEY = "account_type";

    /**
     * Account type meaning "activate for the clicking player's own pass account"; heads tagged {@code player} mean the same.
     */
    public static final String ACCOUNT_TYPE_IDENTITY = "identity";

    private PassHeadItem() {
    }

    /**
     * Returns the namespaced key used to tag a pass head with its pass code.
     * @param plugin The owning plugin.
     * @return The namespaced key.
     */
    private static NamespacedKey passIdKey(Plugin plugin) {
        return new NamespacedKey(plugin, PASS_ID_KEY);
    }

    /**
     * Returns the namespaced key used to tag a pass head with its account type.
     * @param plugin The owning plugin.
     * @return The namespaced key.
     */
    private static NamespacedKey accountTypeKey(Plugin plugin) {
        return new NamespacedKey(plugin, ACCOUNT_TYPE_KEY);
    }

    /**
     * Creates a Player Head that activates the given pass when right-clicked. The
     * item is self-describing through its persistent data container — the
     * {@code mcpass_id} it activates and its {@code account_type} — so activation
     * never depends on the mutable display name or lore.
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
            PersistentDataContainer pdc = meta.getPersistentDataContainer();
            pdc.set(passIdKey(plugin), PersistentDataType.STRING, passId);
            pdc.set(accountTypeKey(plugin), PersistentDataType.STRING, ACCOUNT_TYPE_IDENTITY);
            head.setItemMeta(meta);
        }
        return head;
    }

    /**
     * Reads the pass code a head activates from its persistent data container —
     * never its name or lore, which players can rename or relore freely.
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
     * Reads the account type a head activates for from its persistent data
     * container. A pass head without the tag is treated as an identity head, the
     * default kind MCPass creates.
     * @param plugin The owning plugin (for the PDC namespace).
     * @param item The item to inspect, possibly null.
     * @return The account type, defaulting to {@link #ACCOUNT_TYPE_IDENTITY}.
     */
    public static String readAccountType(Plugin plugin, ItemStack item) {
        if (item == null || !item.hasItemMeta()) {
            return ACCOUNT_TYPE_IDENTITY;
        }
        ItemMeta meta = item.getItemMeta();
        if (meta == null) {
            return ACCOUNT_TYPE_IDENTITY;
        }
        String type = meta.getPersistentDataContainer().get(accountTypeKey(plugin), PersistentDataType.STRING);
        return type == null || type.isBlank() ? ACCOUNT_TYPE_IDENTITY : type;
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
