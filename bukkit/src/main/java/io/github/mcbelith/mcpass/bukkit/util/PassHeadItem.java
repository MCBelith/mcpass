package io.github.mcbelith.mcpass.bukkit.util;

import io.github.mcengine.mclibs.api.account.AccountTypes;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;

import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * The player head that activates a pass when right-clicked.
 *
 * <p>A head bound to nobody is a key: whoever uses it claims the pass and the key is gone, so a player can use it,
 * give it away or sell it. A head bound to one player stays theirs and is never used up.</p>
 *
 * <p>The pass and the account type it activates for are tags in the head's
 * persistent data, never its name or lore, which players can change. A head can also be bound to
 * one player, so that it gives nobody else the pass.</p>
 */
public final class PassHeadItem {

    private static final String PASS_ID_KEY = "mcpass_id";
    private static final String ACCOUNT_TYPE_KEY = "account_type";
    private static final String BOUND_TO_KEY = "bound_to";

    private PassHeadItem() {
    }

    /**
     * Gives a player the head of a pass and tells them. A head that does not fit
     * the inventory drops at their feet. Call it on the thread that owns the
     * player.
     * @param plugin The MCPass plugin, whose name the tags carry.
     * @param player The player.
     * @param passId The pass the head activates.
     * @param boundTo The only player it works for, null for everybody.
     */
    public static void give(Plugin plugin, Player player, String passId, UUID boundTo) {
        hand(player, create(plugin, passId, boundTo));
        player.sendMessage("§aYou received the activation head for pass §f" + passId + "§a.");
    }

    /**
     * Gives a player keys of a pass and tells them. Call it on the thread that owns the player.
     * @param plugin The MCPass plugin.
     * @param player The player.
     * @param passId The pass the keys claim.
     * @param amount How many, 1 to 64.
     */
    public static void giveKeys(Plugin plugin, Player player, String passId, int amount) {
        ItemStack keys = create(plugin, passId, null);
        keys.setAmount(amount);
        hand(player, keys);
        player.sendMessage("§aYou received " + amount + " key(s) of the pass §f" + passId + "§a.");
    }

    /**
     * Puts an item in the inventory, or at the player's feet when it is full.
     * @param player The player.
     * @param item The item.
     */
    public static void hand(Player player, ItemStack item) {
        player.getInventory().addItem(item).values()
            .forEach(left -> player.getWorld().dropItemNaturally(player.getLocation(), left));
    }

    /**
     * Asks whether a head is a key, which is used up.
     * @param plugin The MCPass plugin.
     * @param head The pass head.
     * @return True when the head is bound to nobody.
     */
    public static boolean isKey(Plugin plugin, ItemStack head) {
        return tag(plugin, head, BOUND_TO_KEY).isEmpty();
    }

    /**
     * Asks whether a player has a head of a pass in the inventory. Call it on
     * the thread that owns the player.
     * @param plugin The MCPass plugin.
     * @param player The player.
     * @param passId The pass.
     * @return True when a slot holds one.
     */
    public static boolean isHeldBy(Plugin plugin, Player player, String passId) {
        return Arrays.stream(player.getInventory().getContents())
            .anyMatch(item -> readPassId(plugin, item).filter(passId::equalsIgnoreCase).isPresent());
    }

    private static ItemStack create(Plugin plugin, String passId, UUID boundTo) {
        ItemStack head = new ItemStack(Material.PLAYER_HEAD);
        ItemMeta meta = head.getItemMeta();
        if (meta != null) {
            meta.setDisplayName("§bPass: §f" + passId);
            meta.setLore(List.of(boundTo == null ? "§7Right-click to claim this pass. Used once; you may trade it."
                : "§7Right-click to activate this pass", "§8Pass: §f" + passId));
            PersistentDataContainer tags = meta.getPersistentDataContainer();
            tags.set(new NamespacedKey(plugin, PASS_ID_KEY), PersistentDataType.STRING, passId);
            tags.set(new NamespacedKey(plugin, ACCOUNT_TYPE_KEY), PersistentDataType.STRING, AccountTypes.PLAYER);
            if (boundTo != null) {
                tags.set(new NamespacedKey(plugin, BOUND_TO_KEY), PersistentDataType.STRING, boundTo.toString());
            }
            head.setItemMeta(meta);
        }
        return head;
    }

    /**
     * Reads the pass a head activates.
     * @param plugin The MCPass plugin.
     * @param item The item, possibly null.
     * @return The pass id, empty when the item is not a pass head.
     */
    public static Optional<String> readPassId(Plugin plugin, ItemStack item) {
        return item != null && item.getType() == Material.PLAYER_HEAD
            ? tag(plugin, item, PASS_ID_KEY) : Optional.empty();
    }

    /**
     * Reads the account type a pass head activates for.
     * @param plugin The MCPass plugin.
     * @param head The pass head.
     * @return The account type, {@code player} when the head names none.
     */
    public static String readAccountType(Plugin plugin, ItemStack head) {
        return tag(plugin, head, ACCOUNT_TYPE_KEY).filter(type -> !type.isBlank()).orElse(AccountTypes.PLAYER);
    }

    /**
     * Asks whether a pass head works for a player.
     * @param plugin The MCPass plugin.
     * @param head The pass head.
     * @param playerUuid The player.
     * @return False when the head is bound to another player.
     */
    public static boolean worksFor(Plugin plugin, ItemStack head, UUID playerUuid) {
        return tag(plugin, head, BOUND_TO_KEY).map(playerUuid.toString()::equals).orElse(true);
    }

    private static Optional<String> tag(Plugin plugin, ItemStack item, String key) {
        ItemMeta meta = item.hasItemMeta() ? item.getItemMeta() : null;
        return meta == null ? Optional.empty() : Optional.ofNullable(meta.getPersistentDataContainer()
            .get(new NamespacedKey(plugin, key), PersistentDataType.STRING));
    }
}
