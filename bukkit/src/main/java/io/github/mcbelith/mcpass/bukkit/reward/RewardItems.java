package io.github.mcbelith.mcpass.bukkit.reward;

import io.github.mcbelith.mcpass.api.model.RewardSlot;
import io.github.mcbelith.mcpass.common.MCPassProvider;
import io.github.mcbelith.mcpass.common.cache.PassPageMemory;
import io.github.mcengine.mclibs.bukkit.item.StoredItems;
import java.util.List;
import org.bukkit.inventory.ItemStack;

import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.concurrent.CompletableFuture;
import java.util.function.IntFunction;
import java.util.function.Supplier;

/** Reads and changes the items of a pass. Changes run one after the other, so that two on one page both stay. */
public final class RewardItems {

    /** The slots of a stored page, which are also the numbers of its rewards. */
    private static final int PAGE_SLOTS = 45;

    private final MCPassProvider passes;
    private final PassPageMemory pages;
    private CompletableFuture<?> last = CompletableFuture.completedFuture(null);

    /**
     * @param passes The MCPass API.
     * @param pages The pages the editor keeps, which have to hear about a change.
     */
    public RewardItems(MCPassProvider passes, PassPageMemory pages) {
        this.passes = passes;
        this.pages = pages;
    }

    /**
     * Reads a page.
     * @param passId The pass id in lower case.
     * @param page The one-based page.
     * @return The items by the number of the reward, without the empty places.
     */
    public CompletableFuture<Map<Integer, ItemStack>> read(String passId, int page) {
        return passes.getPassItems(passId, page).thenApply(stored -> {
            ItemStack[] items = StoredItems.decode(stored.orElse(""), PAGE_SLOTS);
            Map<Integer, ItemStack> found = new TreeMap<>();
            for (int number : RewardSlot.NUMBERS) {
                if (number < items.length && items[number] != null) {
                    found.put(number, items[number]);
                }
            }
            return found;
        });
    }

    /**
     * Puts items on a page and leaves the other ones there.
     * @param passId The pass id in lower case.
     * @param page The one-based page, 0 for a new one after the last that holds an item.
     * @param items The items by number, null to take one away.
     * @return The page that was changed.
     */
    public CompletableFuture<Integer> put(String passId, int page, Map<Integer, ItemStack> items) {
        return inTurn(() -> (page > 0 ? CompletableFuture.completedFuture(page) : newPage(passId)).thenCompose(target ->
            read(passId, target).thenCompose(there -> save(passId, target, there, items))));
    }

    /**
     * Adds items at places that are free, and never replaces one.
     * @param passId The pass id in lower case.
     * @param page The one-based page, 0 for the last one, or a new one when it has no room.
     * @param places For each item the number it gets, 0 for the next free one.
     * @param items As many items.
     * @return Where each item is.
     */
    public CompletableFuture<List<RewardSlot>> add(String passId, int page, List<Integer> places, List<ItemStack> items) {
        return inTurn(() -> (page > 0 ? CompletableFuture.completedFuture(page) : passes.getPassItemPageCount(passId))
            .thenCompose(last -> read(passId, Math.max(1, last)).thenCompose(there -> {
                Optional<List<Integer>> here = RewardPlaces.choose(there.keySet(), places);
                if (here.isPresent()) {
                    return fill(passId, Math.max(1, last), there, here.get(), items);
                }
                if (page > 0) {
                    throw new IllegalArgumentException("Page " + page + " has no room for that. These numbers hold a reward: "
                        + there.keySet() + ". Leave the page out to start a new one.");
                }
                return fill(passId, last + 1, new TreeMap<>(), RewardPlaces.choose(Set.of(), places).orElseThrow(() ->
                    new IllegalArgumentException("A page holds 34 rewards, each number once.")), items);
            })));
    }

    private CompletableFuture<List<RewardSlot>> fill(String passId, int page, Map<Integer, ItemStack> there,
                                                     List<Integer> numbers, List<ItemStack> items) {
        Map<Integer, ItemStack> added = new TreeMap<>();
        for (int index = 0; index < items.size(); index++) {
            added.put(numbers.get(index), items.get(index));
        }
        return save(passId, page, there, added).thenApply(target ->
            numbers.stream().map(number -> new RewardSlot(target, number)).toList());
    }

    private CompletableFuture<Integer> save(String passId, int page, Map<Integer, ItemStack> there,
                                            Map<Integer, ItemStack> changes) {
        changes.forEach((number, item) -> {
            if (item == null) {
                there.remove(number);
            } else {
                there.put(number, item);
            }
        });
        String contents = StoredItems.encode(array(there::get));
        return passes.savePassItems(passId, page, contents).thenApply(saved -> {
            pages.refresh(passId, page, contents);
            return page;
        });
    }

    private CompletableFuture<Integer> newPage(String passId) {
        return passes.getPassItemPageCount(passId).thenCompose(count -> count == 0
            ? CompletableFuture.completedFuture(1)
            : read(passId, count).thenApply(items -> items.isEmpty() ? count : count + 1));
    }

    private static ItemStack[] array(IntFunction<ItemStack> items) {
        ItemStack[] page = new ItemStack[PAGE_SLOTS];
        RewardSlot.NUMBERS.forEach(number -> page[number] = items.apply(number));
        return page;
    }

    private synchronized <T> CompletableFuture<T> inTurn(Supplier<CompletableFuture<T>> change) {
        CompletableFuture<T> next = last.handle((done, error) -> null).thenCompose(ready -> change.get());
        last = next;
        return next;
    }
}
