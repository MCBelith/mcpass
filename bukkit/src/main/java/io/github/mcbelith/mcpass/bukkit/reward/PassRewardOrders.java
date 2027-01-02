package io.github.mcbelith.mcpass.bukkit.reward;

import io.github.mcbelith.mcpass.api.model.MCPassDefinition;
import io.github.mcbelith.mcpass.api.model.PassSeason;
import io.github.mcbelith.mcpass.api.model.RewardSlot;
import io.github.mcbelith.mcpass.bukkit.gui.PassHeadResolver;
import io.github.mcbelith.mcpass.common.MCPassProvider;
import io.github.mcbelith.mcpass.common.PassCodes;
import io.github.mcbelith.mcpass.common.cache.PassPageMemory;
import io.github.mcbelith.mcpass.common.reward.PassRewards;
import io.github.mcbelith.mcpass.common.reward.RewardNumbers;
import io.github.mcbelith.mcpass.tools.PassOrderPort;
import io.github.mcbelith.mcpass.tools.PassRewardPort;
import io.github.mcengine.mclibs.api.account.Account;
import io.github.mcengine.mclibs.bukkit.scheduler.PlatformScheduler;
import org.bukkit.Material;
import org.bukkit.Server;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;

import java.time.Instant;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.function.Function;
import java.util.function.Supplier;

/** What the commands and the AI tools do with the rewards of passes. It checks what is asked for before anything changes. */
public final class PassRewardOrders implements PassRewardPort {

    private static final String IN_GAME = "Error: Only a player in the game can use the items of an inventory.";

    /** The slots of the main inventory come first, then the hotbar, as in the inventory a player has open. */
    private static final int HOTBAR_START = 36;

    private final Server server;
    private final PlatformScheduler scheduler;
    private final MCPassProvider passes;
    private final PassOrderPort orders;
    private final RewardItems items;
    private final PassHeadResolver heads;
    private final PassPageMemory pages;

    /**
     * @param server Knows who is online.
     * @param scheduler Reaches the thread of a player.
     * @param passes The MCPass API.
     * @param orders Creates and renames passes.
     * @param items The items of passes.
     * @param heads The heads and names the menus show.
     * @param pages The pages the editor keeps.
     */
    public PassRewardOrders(Server server, PlatformScheduler scheduler, MCPassProvider passes, PassOrderPort orders,
                            RewardItems items, PassHeadResolver heads, PassPageMemory pages) {
        this.server = server;
        this.scheduler = scheduler;
        this.passes = passes;
        this.orders = orders;
        this.items = items;
        this.heads = heads;
        this.pages = pages;
    }

    @Override
    public CompletableFuture<String> create(UUID player, String passId, Map<String, String> values, boolean fromInventory) {
        return guarded(() -> {
            if (fromInventory && online(player) == null) {
                return done(IN_GAME);
            }
            Map<String, String> rest = new HashMap<>(values);
            String texture = rest.remove("head_texture");
            season(PassSeason.OPEN, rest); // refuses a wrong time or cost before the pass is there
            return orders.create(passId, texture == null ? "" : texture).thenCompose(created -> refused(created) ? done(created)
                : then(created, rest.isEmpty() ? done("") : edit(passId, rest)).thenCompose(edited -> !fromInventory
                    ? done(edited) : then(edited, capture(player, passId, 1))));
        });
    }

    @Override
    public CompletableFuture<String> edit(String passId, Map<String, String> changes) {
        return defined(passId, pass -> {
            if (changes.isEmpty()) {
                return done("Error: Say what to change: the name, the head, the start, the end or the cost.");
            }
            String id = pass.getId();
            return passes.getPassSeason(id).thenCompose(season -> {
                PassSeason changed = season(season, changes);
                CompletableFuture<String> answer = changed.equals(season) ? done("")
                    : passes.savePassSeason(id, changed).thenApply(v -> "The pass " + id + " runs " + runs(changed)
                        + ", and a reward without its own cost costs " + shown(changed.cost()) + ".");
                if (changes.containsKey("head_texture")) {
                    answer = answer.thenCompose(text -> passes.savePassDefinition(id, changes.get("head_texture"))
                        .thenApply(v -> {
                            heads.put(id, changes.get("head_texture"));
                            return join(text, "Changed the head of the pass " + id + ".");
                        }));
                }
                if (changes.containsKey("name")) {
                    answer = answer.thenCompose(text -> then(text, orders.rename(id, changes.get("name"))));
                }
                return answer.thenApply(text -> text.isEmpty() ? "The pass " + id + " is already like that." : text);
            });
        });
    }

    private PassSeason season(PassSeason season, Map<String, String> changes) {
        Instant now = Instant.now();
        ZoneId zone = ZoneId.systemDefault();
        return new PassSeason(
            changes.containsKey("starts") ? PassTimes.parse(changes.get("starts"), now, zone) : season.starts(),
            changes.containsKey("ends") ? PassTimes.parse(changes.get("ends"), now, zone) : season.ends(),
            changes.containsKey("cost") ? CostNames.check(changes.get("cost"), passes) : season.cost());
    }

    @Override
    public CompletableFuture<String> read(UUID player, String passId, int page) {
        return defined(passId, pass -> {
            // The console has no account, and an unknown one owns nothing.
            Account account = Account.player(player == null ? new UUID(0, 0) : player);
            return passes.getRewards(account, pass.getId()).thenCompose(rewards ->
                passes.getPassItemPageCount(pass.getId()).thenCombine(items.read(pass.getId(), page), (count, there) ->
                    describe(pass, rewards, page, count, there, player != null)));
        });
    }

    private static String describe(MCPassDefinition pass, PassRewards rewards, int page, int pageCount,
                                   Map<Integer, ItemStack> there, boolean forPlayer) {
        List<String> lines = new ArrayList<>();
        lines.add("Pass " + pass.getId() + (pass.getName().equals(pass.getId()) ? "" : ", shown as " + pass.getName()) + ".");
        lines.add("It runs " + runs(rewards.season()) + (rewards.season().isUpcoming() ? " (not started yet)."
            : rewards.season().hasEnded() ? " (it is over)." : " (open now)."));
        if (forPlayer) {
            lines.add(!rewards.owned() ? "You do not own it." : "You own it with " + rewards.points() + " points, and it is "
                + (rewards.active() ? "your active pass." : "not your active pass."));
        }
        lines.add("Rewards on page " + page + " of " + Math.max(1, pageCount) + ":" + (there.isEmpty() ? " none." : ""));
        there.forEach((number, item) -> {
            RewardSlot slot = new RewardSlot(page, number);
            Boolean collected = rewards.unlocked().get(slot);
            String costs = String.join(", ", rewards.cost(slot).lines(rewards.progress()));
            lines.add("- " + number + ": " + ItemText.of(item) + " for " + (costs.isEmpty() ? "nothing" : costs)
                + (collected == null ? "" : collected ? " (you have it)" : " (unlocked, not taken yet)"));
        });
        return String.join("\n", lines);
    }

    @Override
    public CompletableFuture<String> capture(UUID player, String passId, int page) {
        return defined(passId, pass -> page < 0 ? done("Error: Pages start at 1.") : held(player, inventory -> {
            Map<Integer, ItemStack> found = new HashMap<>();
            for (int number : RewardSlot.NUMBERS) {
                ItemStack item = inventory.getItem(number < HOTBAR_START ? number : number - HOTBAR_START);
                if (item != null && item.getType() != Material.AIR) {
                    found.put(number, item.clone());
                }
            }
            return found;
        }).thenCompose(found -> found == null ? done(IN_GAME) : found.isEmpty()
            ? done("Error: Put the items at 10 to 16 and 18 to 44 of your inventory first. 9 and 17 are not used.")
            : items.put(pass.getId(), page, found).thenApply(target -> "Copied " + found.size() + " item(s) to page " + target
                + " of the pass " + pass.getId() + ". They stay in the inventory too.")));
    }

    @Override
    public CompletableFuture<String> editReward(UUID player, String passId, int page, String numbers, String cost,
                                                String item) {
        return defined(passId, pass -> {
            if (page < 1 || cost.isBlank() && item.isBlank()) {
                return done("Error: Say which page, and the new cost or item.");
            }
            List<Integer> which = RewardNumbers.parse(numbers);
            boolean ofPass = cost.trim().equalsIgnoreCase("default");
            String checked = cost.isBlank() || ofPass ? null : CostNames.check(cost, passes);
            CompletableFuture<String> changed = item.isBlank() ? done("") : putItem(player, pass.getId(), page, which, item);
            if (cost.isBlank()) {
                return changed;
            }
            return changed.thenCompose(text -> refused(text) ? done(text)
                : passes.saveRewardCost(pass.getId(), which.stream().map(number -> new RewardSlot(page, number)).toList(),
                    checked).thenApply(v -> join(text, which.size() + " reward(s) on page " + page + " of the pass "
                        + pass.getId() + " now cost " + (ofPass ? "what the pass says" : shown(checked)) + ".")));
        });
    }

    private CompletableFuture<String> putItem(UUID player, String passId, int page, List<Integer> numbers, String wanted) {
        String text = wanted.trim();
        CompletableFuture<ItemStack> item;
        if (text.equalsIgnoreCase("remove")) {
            item = CompletableFuture.completedFuture(null);
        } else if (text.equalsIgnoreCase("hand") || text.matches("(?i)slot:[0-9]{1,2}")) {
            int number = text.equalsIgnoreCase("hand") ? -1 : Integer.parseInt(text.substring(5));
            if (number != -1 && !RewardSlot.isNumber(number)) {
                return done("Error: An inventory slot is 10 to 16 or 18 to 44.");
            }
            item = held(player, inventory -> number == -1 ? inventory.getItemInMainHand().clone()
                : inventory.getItem(number < HOTBAR_START ? number : number - HOTBAR_START));
        } else {
            item = CompletableFuture.completedFuture(plain(text));
        }
        return item.thenCompose(found -> {
            boolean remove = text.equalsIgnoreCase("remove");
            if (!remove && (found == null || found.getType() == Material.AIR)) {
                return done("Error: There is no item in that hand or slot, or the player is not in the game.");
            }
            Map<Integer, ItemStack> change = new HashMap<>();
            numbers.forEach(number -> change.put(number, remove ? null : found.clone()));
            return items.put(passId, page, change).thenApply(target -> remove
                ? "Removed the item(s) at " + numbers.size() + " place(s) on page " + page + " of the pass " + passId + "."
                : "Put " + ItemText.of(found) + " at " + numbers.size() + " place(s) on page " + page + " of the pass "
                    + passId + ".");
        });
    }

    /** Reads an item such as {@code diamond} or {@code diamond:5}. */
    private static ItemStack plain(String text) {
        String[] words = text.replaceFirst("(?i)^minecraft:", "").split(":");
        Material material = Material.matchMaterial(words[0]);
        boolean counted = words.length == 2 && words[1].matches("[0-9]{1,2}");
        if (material == null || !material.isItem() || material == Material.AIR || words.length > 1 && !counted) {
            throw new IllegalArgumentException(
                "'" + text + "' is no item. Write hand, slot:10, remove, or an item such as diamond:5.");
        }
        int amount = counted ? Integer.parseInt(words[1]) : 1;
        if (amount < 1 || amount > material.getMaxStackSize()) {
            throw new IllegalArgumentException("A stack of " + words[0] + " holds 1 to " + material.getMaxStackSize() + ".");
        }
        return new ItemStack(material, amount);
    }

    @Override
    public CompletableFuture<String> delete(String passId) {
        return defined(passId, pass -> passes.deletePass(pass.getId()).thenApply(v -> {
            heads.remove(pass.getId());
            pages.forget(pass.getId());
            return "Deleted the pass " + pass.getId() + " with its rewards, for everybody who had it.";
        }));
    }

    @Override
    public CompletableFuture<String> unlock(UUID player, int page, int number) {
        return guarded(() -> {
            RewardSlot slot = new RewardSlot(page, number);
            Account account = Account.player(player);
            return passes.getActivePass(account).thenCompose(active -> active.isEmpty()
                ? done("Error: You have no active pass.")
                : passes.unlockReward(account, active.get().getMcpassId(), slot)
                    .thenApply(result -> (result.isDone() ? "" : "Error: ") + result.text()));
        });
    }

    private CompletableFuture<String> defined(String passId, Function<MCPassDefinition, CompletableFuture<String>> work) {
        String id = PassCodes.lower(passId.trim());
        return guarded(() -> passes.getPassDefinition(id).thenCompose(pass -> pass.isEmpty()
            ? done("Error: There is no pass " + id + ".") : work.apply(pass.get())));
    }

    /** Turns a refusal of what was asked for into the answer. */
    private static CompletableFuture<String> guarded(Supplier<CompletableFuture<String>> work) {
        return CompletableFuture.completedFuture(null).thenCompose(start -> work.get()).exceptionallyCompose(error -> {
            Throwable cause = error.getCause() == null ? error : error.getCause();
            return cause instanceof IllegalArgumentException ? done("Error: " + cause.getMessage())
                : CompletableFuture.failedFuture(error);
        });
    }

    /** Reads the inventory on the thread of the player; null when they are not in the game. */
    private <T> CompletableFuture<T> held(UUID uuid, Function<PlayerInventory, T> read) {
        Player player = online(uuid);
        if (player == null) {
            return CompletableFuture.completedFuture(null);
        }
        CompletableFuture<T> answer = new CompletableFuture<>();
        scheduler.runForEntity(player, () -> {
            try {
                answer.complete(read.apply(player.getInventory()));
            } catch (RuntimeException e) {
                answer.completeExceptionally(e);
            }
        }, () -> answer.complete(null));
        return answer;
    }

    private Player online(UUID uuid) {
        return uuid == null ? null : server.getPlayer(uuid);
    }

    private static String runs(PassSeason season) {
        return "from " + PassTimes.show(season.starts(), "the beginning") + " to "
            + PassTimes.show(season.ends(), "no end");
    }

    private static String shown(String cost) {
        return cost.isBlank() || cost.equals("free") ? "nothing" : cost;
    }

    private static boolean refused(String answer) {
        return answer.startsWith("Error: ");
    }

    /** Adds the answer of the next step. A refusal of it is told after what was done. */
    private static CompletableFuture<String> then(String before, CompletableFuture<String> next) {
        return next.thenApply(text -> join(before, text));
    }

    private static String join(String before, String next) {
        return before.isEmpty() ? next : next.isEmpty() ? before
            : before + " " + (refused(next) ? "But: " + next.substring(7) : next);
    }

    private static CompletableFuture<String> done(String answer) {
        return CompletableFuture.completedFuture(answer);
    }
}
