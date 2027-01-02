package io.github.mcbelith.mcpass.bukkit.reward;

import io.github.mcbelith.mcpass.api.model.RewardSlot;
import io.github.mcengine.mclibs.bukkit.item.PluginItemLookup;
import io.github.mcengine.mclibs.bukkit.scheduler.PlatformScheduler;
import org.bukkit.Material;
import org.bukkit.Server;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;

import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.function.Function;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Finds the item somebody names for a reward: one they have, one of a plugin, or one of Minecraft. An item of a plugin keeps
 * its data, which its material alone does not have. A future fails with an {@link IllegalArgumentException} for the person
 * who asked.
 *
 * @param server Knows who is online, and the plugins that make items.
 * @param scheduler Reaches the thread of a player.
 */
public record WantedItems(Server server, PlatformScheduler scheduler) {

    static final String IN_GAME = "Only a player in the game can use the items of an inventory.";

    /** The slots of the main inventory come first, then the hotbar, as in the inventory a player has open. */
    private static final int HOTBAR_START = 36;

    private static final Pattern AMOUNT = Pattern.compile("(.+?)(?::([0-9]{1,3}))?");

    /** {@return whether a player is in the game} */
    boolean isOnline(UUID player) {
        return online(player) != null;
    }

    /** {@return copies of the items at 10 to 16 and 18 to 44 of an inventory, by these numbers} */
    CompletableFuture<Map<Integer, ItemStack>> inventory(UUID player) {
        return read(player, inventory -> {
            Map<Integer, ItemStack> found = new TreeMap<>();
            for (int number : RewardSlot.NUMBERS) {
                ItemStack item = at(inventory, number);
                if (!isEmpty(item)) {
                    found.put(number, item.clone());
                }
            }
            return found;
        });
    }

    /**
     * Finds an item.
     * @param player The player who asked, or null.
     * @param wanted {@code hand}, {@code slot:10}, {@code mcbackpack:backpack_27}, {@code diamond:5}, or an item with its
     *               data as in the give command.
     * @return A copy that can be stored.
     */
    CompletableFuture<ItemStack> find(UUID player, String wanted) {
        String text = wanted.trim();
        boolean hand = text.equalsIgnoreCase("hand");
        if (!hand && !text.matches("(?i)slot:[0-9]{1,2}")) {
            return CompletableFuture.completedFuture(named(text));
        }
        int number = hand ? 0 : Integer.parseInt(text.substring(5));
        if (!hand && !RewardSlot.isNumber(number)) {
            throw new IllegalArgumentException("An inventory slot is 10 to 16 or 18 to 44.");
        }
        return read(player, inventory -> {
            ItemStack item = hand ? inventory.getItemInMainHand() : at(inventory, number);
            if (isEmpty(item)) {
                throw new IllegalArgumentException("There is no item in that hand or slot.");
            }
            return checked(item.clone());
        });
    }

    /** {@return the item, when every player can get a copy of it} */
    ItemStack checked(ItemStack item) {
        if (PluginItemLookup.isUnique(server, item)) {
            throw new IllegalArgumentException(ItemText.of(item) + " exists only once, so every player would get the same one. "
                + "Use a new one" + known(" instead: "));
        }
        return item;
    }

    /** {@return what a reward can be besides the items of Minecraft, for the AI} */
    CompletableFuture<String> describe(UUID player) {
        StringBuilder text = new StringBuilder("Items of plugins:");
        Map<String, String> names = PluginItemLookup.names(server);
        names.forEach((name, meaning) -> text.append("\n- ").append(name).append(": ").append(meaning));
        text.append(names.isEmpty() ? " none." : "").append("\nIn the inventory of the player:");
        return !isOnline(player) ? CompletableFuture.completedFuture(text.append(" nobody in the game asked.").toString())
            : inventory(player).thenApply(items -> {
                items.forEach((number, item) -> text.append("\n- slot:").append(number).append(": ").append(ItemText.of(item)));
                return text.append(items.isEmpty() ? " nothing at 10 to 16 and 18 to 44." : "").toString();
            });
    }

    private ItemStack named(String text) {
        Matcher parts = AMOUNT.matcher(text);
        if (!parts.matches()) {
            throw new IllegalArgumentException("Say which item.");
        }
        ItemStack item = PluginItemLookup.create(server, parts.group(1)).orElseGet(() -> ofMinecraft(parts.group(1)));
        int amount = parts.group(2) == null ? 1 : Integer.parseInt(parts.group(2));
        if (amount < 1 || amount > item.getMaxStackSize()) {
            throw new IllegalArgumentException("A stack of " + parts.group(1) + " holds 1 to " + item.getMaxStackSize() + ".");
        }
        item.setAmount(amount);
        return item;
    }

    private ItemStack ofMinecraft(String name) {
        if (name.contains("[")) {
            return server.getItemFactory().createItemStack(name);
        }
        Material material = Material.matchMaterial(name);
        if (material == null || !material.isItem() || material == Material.AIR) {
            throw new IllegalArgumentException("'" + name + "' is no item. Write hand, slot:10, or an item such as diamond:5"
                + known(". Items of plugins: "));
        }
        return new ItemStack(material);
    }

    private String known(String before) {
        Map<String, String> names = PluginItemLookup.names(server);
        return names.isEmpty() ? "." : before + String.join(", ", names.keySet()) + ".";
    }

    private static ItemStack at(PlayerInventory inventory, int number) {
        return inventory.getItem(number < HOTBAR_START ? number : number - HOTBAR_START);
    }

    private static boolean isEmpty(ItemStack item) {
        return item == null || item.getType() == Material.AIR;
    }

    /** Reads the inventory on the thread of the player. */
    private <T> CompletableFuture<T> read(UUID uuid, Function<PlayerInventory, T> read) {
        Player player = online(uuid);
        if (player == null) {
            throw new IllegalArgumentException(IN_GAME);
        }
        CompletableFuture<T> answer = new CompletableFuture<>();
        scheduler.runForEntity(player, () -> {
            try {
                answer.complete(read.apply(player.getInventory()));
            } catch (RuntimeException e) {
                answer.completeExceptionally(e);
            }
        }, () -> answer.completeExceptionally(new IllegalArgumentException(IN_GAME)));
        return answer;
    }

    private Player online(UUID uuid) {
        return uuid == null ? null : server.getPlayer(uuid);
    }
}
