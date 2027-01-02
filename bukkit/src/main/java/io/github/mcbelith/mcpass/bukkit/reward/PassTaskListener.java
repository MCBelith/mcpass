package io.github.mcbelith.mcpass.bukkit.reward;

import io.github.mcbelith.mcpass.common.MCPassProvider;
import io.github.mcbelith.mcpass.common.reward.PassTaskTracker;
import io.github.mcbelith.mcpass.common.reward.TaskType;
import io.github.mcengine.mclibs.api.account.Account;
import io.github.mcengine.mclibs.bukkit.scheduler.PlatformScheduler;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.entity.Item;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.entity.EntityPickupItemEvent;
import org.bukkit.event.inventory.CraftItemEvent;
import org.bukkit.event.inventory.InventoryAction;
import org.bukkit.event.player.PlayerFishEvent;
import org.bukkit.event.player.PlayerItemConsumeEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.ItemStack;

import java.util.Arrays;
import java.util.Collections;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Level;
import java.util.logging.Logger;

/** Tells MCPass what players do. Nothing here waits: counting happens in memory. */
public final class PassTaskListener implements Listener {

    /** How many placed blocks are remembered, so that placing and breaking one again counts for nothing. */
    private static final int PLACED_BLOCKS = 100_000;

    /** How many chunks of a player are remembered, so that stepping over a border again counts for nothing. */
    private static final int WALKED_CHUNKS = 64;

    /** A block or a chunk. */
    private record Place(UUID world, int x, int y, int z) {
    }

    private final MCPassProvider passes;
    private final PassTaskTracker tracker;
    private final PlatformScheduler scheduler;
    private final Logger logger;
    // shortcut: placed blocks are forgotten at a restart; store them when players abuse that.
    private final Set<Place> placed = Collections.synchronizedSet(RecentPlaces.of(PLACED_BLOCKS));
    private final Map<UUID, Set<Place>> walked = new ConcurrentHashMap<>();

    /**
     * @param passes Counts.
     * @param tracker Hears who comes and goes.
     * @param scheduler Looks at a player a moment later.
     * @param logger Where a failed read or save is reported.
     */
    public PassTaskListener(MCPassProvider passes, PassTaskTracker tracker, PlatformScheduler scheduler, Logger logger) {
        this.passes = passes;
        this.tracker = tracker;
        this.scheduler = scheduler;
        this.logger = logger;
    }

    /** Starts to count for a player who came online. */
    @EventHandler(priority = EventPriority.MONITOR)
    public void onJoin(PlayerJoinEvent event) {
        log(tracker.track(account(event.getPlayer())));
    }

    /** Saves what a player did who leaves. */
    @EventHandler(priority = EventPriority.MONITOR)
    public void onQuit(PlayerQuitEvent event) {
        walked.remove(event.getPlayer().getUniqueId());
        log(tracker.unload(account(event.getPlayer())));
    }

    /** Counts a kill. */
    @EventHandler(priority = EventPriority.MONITOR)
    public void onDeath(EntityDeathEvent event) {
        LivingEntity dead = event.getEntity();
        Player killer = dead.getKiller();
        if (killer != null && killer != dead) {
            count(killer, TaskType.KILL, dead.getType().getKey().getKey(), 1);
        }
    }

    /** Counts a block, unless a player placed it. */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onBreak(BlockBreakEvent event) {
        if (!placed.remove(place(event.getBlock()))) {
            count(event.getPlayer(), TaskType.MINE, key(event.getBlock().getType()), 1);
        }
    }

    /** Counts a placed block and remembers it. */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onPlace(BlockPlaceEvent event) {
        placed.add(place(event.getBlock()));
        count(event.getPlayer(), TaskType.PLACE, key(event.getBlock().getType()), 1);
    }

    /** Counts picked up items, unless a player threw them away. */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onPickup(EntityPickupItemEvent event) {
        ItemStack item = event.getItem().getItemStack();
        if (event.getEntity() instanceof Player player && event.getItem().getThrower() == null) {
            count(player, TaskType.COLLECT, key(item.getType()), item.getAmount() - event.getRemaining());
        }
    }

    /** Counts crafted items. */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onCraft(CraftItemEvent event) {
        if (!(event.getWhoClicked() instanceof Player player) || event.getAction() == InventoryAction.NOTHING) {
            return;
        }
        Material type = event.getRecipe().getResult().getType();
        if (!event.isShiftClick()) {
            count(player, TaskType.CRAFT, key(type), event.getRecipe().getResult().getAmount());
            return;
        }
        // A shift click crafts as often as it can, so what arrived in the inventory is counted.
        int before = held(player, type);
        scheduler.runForEntityLater(player, () -> count(player, TaskType.CRAFT, key(type), held(player, type) - before), 1);
    }

    /** Counts a catch. */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onFish(PlayerFishEvent event) {
        if (event.getState() == PlayerFishEvent.State.CAUGHT_FISH && event.getCaught() instanceof Item item) {
            count(event.getPlayer(), TaskType.FISH, key(item.getItemStack().getType()), 1);
        }
    }

    /** Counts food and drinks. */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onEat(PlayerItemConsumeEvent event) {
        count(event.getPlayer(), TaskType.EAT, key(event.getItem().getType()), 1);
    }

    /** Counts a chunk the player walks into, not one they were in a moment ago, fly to or ride to. */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onMove(PlayerMoveEvent event) {
        Location from = event.getFrom();
        Location to = event.getTo();
        if (to == null || from.getBlockX() >> 4 == to.getBlockX() >> 4 && from.getBlockZ() >> 4 == to.getBlockZ() >> 4) {
            return;
        }
        Player player = event.getPlayer();
        if (player.isFlying() || player.isGliding() || player.isInsideVehicle()) {
            return;
        }
        Place chunk = new Place(to.getWorld().getUID(), to.getBlockX() >> 4, 0, to.getBlockZ() >> 4);
        if (walked.computeIfAbsent(player.getUniqueId(), id -> RecentPlaces.of(WALKED_CHUNKS)).add(chunk)) {
            count(player, TaskType.WALK_CHUNKS, "", 1);
        }
    }

    private void count(Player player, TaskType type, String target, int amount) {
        passes.countTask(account(player), type, target, amount);
    }

    private static Place place(Block block) {
        return new Place(block.getWorld().getUID(), block.getX(), block.getY(), block.getZ());
    }

    private static String key(Material material) {
        return material.getKey().getKey();
    }

    private static int held(Player player, Material type) {
        return Arrays.stream(player.getInventory().getStorageContents())
            .filter(item -> item != null && item.getType() == type).mapToInt(ItemStack::getAmount).sum();
    }

    private static Account account(Player player) {
        return Account.player(player.getUniqueId());
    }

    private void log(CompletableFuture<Void> work) {
        work.exceptionally(error -> {
            logger.log(Level.WARNING, "Could not read or save what a player does for a pass", error);
            return null;
        });
    }
}
