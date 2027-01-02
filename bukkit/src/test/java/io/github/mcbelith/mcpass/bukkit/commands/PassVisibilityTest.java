package io.github.mcbelith.mcpass.bukkit.commands;

import io.github.mcbelith.mcpass.bukkit.tabcompleter.MCPassTabCompleter;
import io.github.mcbelith.mcpass.common.MCPassProvider;
import org.bukkit.command.Command;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Checks that a player hears only about the {@code /mcpass} subcommands they may use. */
class PassVisibilityTest {

    private final Player player = mock(Player.class);
    private final MCPassCommand command =
        new MCPassCommand(null, null, mock(MCPassProvider.class), null, null, null, null, null);

    @Test
    void helpNamesOnlyWhatThePlayerMayUse() {
        when(player.hasPermission(PassPermissions.LIST)).thenReturn(true);

        String help = answerTo("help");

        assertTrue(help.contains("/mcpass list"), help);
        for (String hidden : List.of("gui", "get", "unlock", "create", "editor", "give", "currency", "version")) {
            assertFalse(help.contains("/mcpass " + hidden), help);
        }
    }

    @Test
    void aSubcommandWithoutItsNodeIsRefused() {
        for (String subcommand : List.of("gui", "menu", "get", "list", "active", "level", "unlock", "create",
                "editor", "give", "texture", "currency", "all", "grant", "points", "rename", "rewards", "info",
                "capture", "cost", "season", "delete")) {
            assertTrue(answerTo(subcommand).endsWith("You do not have permission to use that."), subcommand);
        }
    }

    @Test
    void tabOffersOnlyWhatThePlayerMayUse() {
        when(player.hasPermission(PassPermissions.LEVEL)).thenReturn(true);

        assertEquals(List.of("help", "level"),
            new MCPassTabCompleter(() -> true, List::of).onTabComplete(player, mock(Command.class), "mcpass", new String[]{""}));
    }

    @Test
    void theArgumentsOfASubcommandNeedItsNode() {
        MCPassTabCompleter tab = new MCPassTabCompleter(() -> true, () -> List.of("gold", "silver"));
        assertEquals(List.of(), tab.onTabComplete(player, mock(Command.class), "mcpass", new String[]{"delete", ""}));
        when(player.hasPermission(PassPermissions.DELETE)).thenReturn(true);
        assertEquals(List.of("gold"), tab.onTabComplete(player, mock(Command.class), "mcpass", new String[]{"delete", "G"}));
        assertEquals(List.of("confirm"),
            tab.onTabComplete(player, mock(Command.class), "mcpass", new String[]{"delete", "gold", ""}));
    }

    @Test
    void unlockIsNotOfferedWithoutMCEconomy() {
        when(player.hasPermission(PassPermissions.UNLOCK)).thenReturn(true);

        assertFalse(answerTo("help").contains("unlock"));
        assertEquals(List.of("help"),
            new MCPassTabCompleter(() -> false, List::of).onTabComplete(player, mock(Command.class), "mcpass", new String[]{""}));
    }

    private String answerTo(String... args) {
        command.onCommand(player, mock(Command.class), "mcpass", args);
        ArgumentCaptor<String> sent = ArgumentCaptor.forClass(String.class);
        verify(player, atLeastOnce()).sendMessage(sent.capture());
        return String.join("\n", sent.getAllValues());
    }
}
