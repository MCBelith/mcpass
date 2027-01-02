package io.github.mcbelith.mcpass.bukkit.commands;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import io.github.mcbelith.mcpass.api.model.MCPassDefinition;
import io.github.mcbelith.mcpass.common.MCPassProvider;
import io.github.mcengine.mclibs.bukkit.message.PlayerAlerts;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import org.bukkit.Server;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class PassOrdersTest {

    private static final UUID ANN = new UUID(1, 2);

    private final MCPassProvider passes = mock(MCPassProvider.class);
    private final PlayerAlerts alerts = mock(PlayerAlerts.class);
    private final Plugin plugin = mock(Plugin.class);
    private final PassOrders orders = new PassOrders(this.plugin, this.passes, null, null, null, this.alerts);

    @BeforeEach
    void setUp() {
        Player ann = mock(Player.class);
        when(ann.getName()).thenReturn("Ann");
        when(ann.getUniqueId()).thenReturn(ANN);
        Server server = mock(Server.class);
        when(server.getPlayerExact("Ann")).thenReturn(ann);
        when(this.plugin.getServer()).thenReturn(server);
        when(this.passes.getPassDefinition("summer"))
            .thenReturn(CompletableFuture.completedFuture(Optional.of(mock(MCPassDefinition.class))));
        when(this.passes.createPass(any(), any())).thenReturn(CompletableFuture.completedFuture(null));
        when(this.passes.addPoints(any(), any(), eq(5))).thenReturn(CompletableFuture.completedFuture(null));
    }

    @Test
    void aPlayerIsToldWhatTheyWereGiven() {
        owns(false);
        assertEquals("Gave Ann the pass summer.", this.orders.give("Ann", "Summer").join());
        verify(this.alerts).good(ANN, "pass_received", "You got the pass summer.");

        owns(true);
        this.orders.givePoints("Ann", "summer", 5).join();
        verify(this.alerts).good(ANN, "points_received", "You got 5 points on the pass summer.");
    }

    @Test
    void nobodyIsToldAboutARefusal() {
        owns(true);
        this.orders.give("Ann", "summer").join();
        owns(false);
        this.orders.givePoints("Ann", "summer", 5).join();
        verifyNoInteractions(this.alerts);
    }

    private void owns(boolean owned) {
        when(this.passes.hasPass(any(), any())).thenReturn(CompletableFuture.completedFuture(owned));
    }
}
