package io.github.mcbelith.mcpass.bukkit.reward;

import io.github.mcbelith.mcpass.api.model.RewardSlot;
import io.github.mcbelith.mcpass.common.reward.RewardHands;
import io.github.mcengine.mclibs.api.account.Account;
import io.github.mcengine.mclibs.api.account.AccountTypes;
import io.github.mcengine.mclibs.bukkit.scheduler.PlatformScheduler;
import org.bukkit.Material;
import org.bukkit.Server;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;

import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.function.BiFunction;
import java.util.function.Function;

/**
 * Takes items from players and hands rewards out, on the thread of the player.
 *
 * @param server Knows who is online.
 * @param scheduler Reaches the thread of a player.
 * @param items Reads a reward by pass and page.
 */
public record PlayerRewardHands(Server server, PlatformScheduler scheduler,
        BiFunction<String, Integer, CompletableFuture<Map<Integer, ItemStack>>> items) implements RewardHands {

    @Override
    public CompletableFuture<Boolean> exists(String passId, RewardSlot slot) {
        return items.apply(passId, slot.page()).thenApply(page -> page.containsKey(slot.number()));
    }

    @Override
    public CompletableFuture<Boolean> take(Account account, Map<String, Integer> wanted) {
        return with(account, false, player -> {
            PlayerInventory inventory = player.getInventory();
            for (Map.Entry<String, Integer> want : wanted.entrySet()) {
                Material material = Material.matchMaterial(want.getKey());
                if (material == null || plain(inventory, material) < want.getValue()) {
                    return false;
                }
            }
            wanted.forEach((name, amount) -> take(inventory, Material.matchMaterial(name), amount));
            return true;
        });
    }

    @Override
    public CompletableFuture<Given> give(Account account, String passId, RewardSlot slot) {
        return items.apply(passId, slot.page()).thenCompose(page -> {
            ItemStack item = page.get(slot.number());
            if (item == null) {
                return CompletableFuture.failedFuture(new IllegalStateException("The reward was removed"));
            }
            return with(account, Given.NOT_ONLINE, player -> {
                if (player.getInventory().firstEmpty() < 0) {
                    return Given.NO_ROOM;
                }
                player.getInventory().addItem(item);
                return Given.YES;
            });
        });
    }

    /** Counts what has no name, enchantment or other data, so that nobody pays with a special item by mistake. */
    private static int plain(PlayerInventory inventory, Material material) {
        ItemStack sample = new ItemStack(material);
        int found = 0;
        for (ItemStack stack : inventory.getStorageContents()) {
            found += stack != null && stack.isSimilar(sample) ? stack.getAmount() : 0;
        }
        return found;
    }

    private static void take(PlayerInventory inventory, Material material, int amount) {
        ItemStack sample = new ItemStack(material);
        int left = amount;
        ItemStack[] contents = inventory.getStorageContents();
        for (int slot = 0; slot < contents.length && left > 0; slot++) {
            ItemStack stack = contents[slot];
            if (stack != null && stack.isSimilar(sample)) {
                int taken = Math.min(left, stack.getAmount());
                left -= taken;
                ItemStack rest = stack.clone();
                rest.setAmount(stack.getAmount() - taken);
                inventory.setItem(slot, taken == stack.getAmount() ? null : rest);
            }
        }
    }

    /** Runs work on the thread of the player; answers {@code away} when they are not online. */
    private <T> CompletableFuture<T> with(Account account, T away, Function<Player, T> work) {
        Player player = AccountTypes.PLAYER.equals(account.type()) ? server.getPlayer(account.uuid()) : null;
        if (player == null) {
            return CompletableFuture.completedFuture(away);
        }
        CompletableFuture<T> answer = new CompletableFuture<>();
        scheduler.runForEntity(player, () -> {
            try {
                answer.complete(player.isOnline() ? work.apply(player) : away);
            } catch (RuntimeException e) {
                answer.completeExceptionally(e);
            }
        }, () -> answer.complete(away));
        return answer;
    }
}
