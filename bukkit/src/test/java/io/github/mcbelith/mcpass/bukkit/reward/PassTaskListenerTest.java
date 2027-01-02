package io.github.mcbelith.mcpass.bukkit.reward;

import io.github.mcbelith.mcpass.common.MCPassProvider;
import io.github.mcbelith.mcpass.common.reward.TaskType;
import io.github.mcengine.mclibs.api.account.Account;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

/** Which actions count for a task, and which tricks do not. */
class PassTaskListenerTest {

    private static final Account ACCOUNT = Account.player(new UUID(0, 1));

    private final MCPassProvider passes = mock(MCPassProvider.class);
    private final PassTaskListener listener = new PassTaskListener(passes, null, null, null);
    private final Player player = mock(Player.class);
    private final World world = mock(World.class);

    @BeforeEach
    void setUp() {
        when(player.getUniqueId()).thenReturn(ACCOUNT.uuid());
        when(world.getUID()).thenReturn(new UUID(0, 5));
    }

    @Test
    void aBlockThePlayerPlacedDoesNotCountAsMined() {
        Block block = mock(Block.class);
        when(block.getWorld()).thenReturn(world);
        when(block.getType()).thenReturn(Material.IRON_ORE);
        BlockPlaceEvent place = mock(BlockPlaceEvent.class);
        when(place.getBlock()).thenReturn(block);
        when(place.getPlayer()).thenReturn(player);

        listener.onPlace(place);
        listener.onBreak(new BlockBreakEvent(block, player));
        verify(passes).countTask(ACCOUNT, TaskType.PLACE, "iron_ore", 1);
        verifyNoMoreInteractions(passes);

        listener.onBreak(new BlockBreakEvent(block, player));
        verify(passes).countTask(ACCOUNT, TaskType.MINE, "iron_ore", 1);
    }

    @Test
    void onlyNewChunksCountAndOnlyOnFoot() {
        walk(0, 5);   // the same chunk
        walk(5, 17);
        walk(17, 5);
        walk(5, 17);  // back and forth over a border
        verify(passes, times(2)).countTask(ACCOUNT, TaskType.WALK_CHUNKS, "", 1);
        when(player.isFlying()).thenReturn(true);
        walk(17, 33);
        verifyNoMoreInteractions(passes);
        when(player.isFlying()).thenReturn(false);
        walk(17, 33);
        verify(passes, times(3)).countTask(ACCOUNT, TaskType.WALK_CHUNKS, "", 1);
    }

    private void walk(int from, int to) {
        listener.onMove(new PlayerMoveEvent(player, new Location(world, from, 64, 0), new Location(world, to, 64, 0)));
    }
}
