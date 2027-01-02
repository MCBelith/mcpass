package io.github.mcbelith.mcpass.bukkit.commands;

import io.github.mcbelith.mcpass.api.model.MCPassDefinition;
import io.github.mcbelith.mcpass.bukkit.util.PassHeadItem;
import io.github.mcbelith.mcpass.bukkit.util.Replies;
import io.github.mcbelith.mcpass.common.MCPassProvider;
import io.github.mcengine.mclibs.api.account.Account;
import io.github.mcengine.mclibs.bukkit.scheduler.PlatformScheduler;
import org.bukkit.command.Command;
import org.bukkit.entity.Player;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.plugin.Plugin;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;

import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.when;

/**
 * Checks who gets a pass head from {@code /mcpass get}.
 */
class MCPassCommandGetTest {

    private final Plugin plugin = mock(Plugin.class);
    private final MCPassProvider passes = mock(MCPassProvider.class);
    private final Player player = mock(Player.class);
    private final PlayerInventory inventory = mock(PlayerInventory.class);
    private final Account account = Account.player(UUID.randomUUID());
    private MockedStatic<PassHeadItem> heads;
    private MCPassCommand command;

    @BeforeEach
    void setUp() {
        PlatformScheduler scheduler = mock(PlatformScheduler.class);
        doAnswer(call -> {
            call.<Runnable>getArgument(1).run();
            return null;
        }).when(scheduler).runForEntity(any(), any());
        when(player.getUniqueId()).thenReturn(account.uuid());
        when(player.getInventory()).thenReturn(inventory);
        when(passes.getPassDefinition("vip"))
            .thenReturn(CompletableFuture.completedFuture(Optional.of(mock(MCPassDefinition.class))));
        when(player.hasPermission("mcpass.get")).thenReturn(true);
        owns(true);
        heads = mockStatic(PassHeadItem.class);
        command = new MCPassCommand(plugin, scheduler, passes, mock(Replies.class), null, null, null, null);
    }

    @AfterEach
    void tearDown() {
        heads.close();
    }

    @Test
    @DisplayName("The owner of a pass gets a head that works only for them")
    void owner() {
        get();
        heads.verify(() -> PassHeadItem.give(plugin, player, "vip", account.uuid()));
    }

    @Test
    @DisplayName("Another pass needs the permission node")
    void notOwned() {
        owns(false);
        get();
        heads.verify(() -> PassHeadItem.give(any(), any(), any(), any()), never());

        when(player.hasPermission("mcpass.get.any")).thenReturn(true);
        get();
        heads.verify(() -> PassHeadItem.give(plugin, player, "vip", null));
    }

    @Test
    @DisplayName("A player with a head of the pass or a full inventory gets none")
    void noSecondHead() {
        heads.when(() -> PassHeadItem.isHeldBy(plugin, player, "vip")).thenReturn(true, false);
        get();
        when(inventory.firstEmpty()).thenReturn(-1);
        get();
        heads.verify(() -> PassHeadItem.give(any(), any(), any(), any()), never());
    }

    private void owns(boolean owned) {
        when(passes.hasPass(account, "vip")).thenReturn(CompletableFuture.completedFuture(owned));
    }

    private void get() {
        command.onCommand(player, mock(Command.class), "mcpass", new String[]{"get", "VIP"});
    }
}
