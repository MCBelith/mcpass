package io.github.mcbelith.mcpass.tools;

import io.github.mcbelith.mcpass.api.model.MCPass;
import io.github.mcbelith.mcpass.api.model.MCPassDefinition;
import io.github.mcengine.mclibs.api.account.Account;
import io.github.mcengine.mclibs.api.agent.AgentTool;
import io.github.mcengine.mclibs.api.agent.ToolCaller;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PassToolsTest {

    /** A caller whose account MCAgents could not name. */
    private static final ToolCaller UNREADABLE = new ToolCaller(null, null);

    private final UUID player = UUID.randomUUID();
    private final UUID other = UUID.randomUUID();
    private FakePort port;
    private ToolCaller caller;

    @BeforeEach
    void setUp() {
        port = new FakePort();
        port.online.add(player);
        caller = new ToolCaller("player", player.toString());
        port.passes.add(new FakePort.Pass(Account.player(player), "season1", true, 40, null));
        port.passes.add(new FakePort.Pass(Account.player(player), "event", false, 5, Instant.parse("2030-01-01T00:00:00Z")));
        port.passes.add(new FakePort.Pass(Account.player(other), "secret", true, 999, null));
    }

    @Test
    void listsOnlyTheCallersOwnPasses() {
        String answer = new MyPassesTool(port).execute(Map.of("player", other.toString()), caller).join();
        assertTrue(answer.startsWith("Your passes (2):"), answer);
        assertTrue(answer.contains("- season1 (active): 40 points, level 0, never ends"), answer);
        assertTrue(answer.contains("- event: 5 points, level 0, ends 2030-01-01T00:00:00Z"), answer);
        assertEquals(List.of(Account.player(player)), port.asked);
    }

    @Test
    void readsTheActivePass() {
        assertEquals("Your active pass:\n- season1 (active): 40 points, level 0, never ends",
            new MyActivePassTool(port).execute(Map.of(), caller).join());
        port.passes.clear();
        assertEquals(MyActivePassTool.NONE, new MyActivePassTool(port).execute(Map.of(), caller).join());
    }

    @Test
    void refusesCallersThatAreNotOnlinePlayers() {
        AgentTool tool = new MyPassesTool(port);
        assertEquals(PassTools.NOT_A_PLAYER, tool.execute(Map.of(), new ToolCaller("server", "x")).join());
        assertEquals(PassTools.NOT_A_PLAYER, tool.execute(Map.of(), UNREADABLE).join());
        assertEquals(PassTools.NOT_A_PLAYER,
            tool.execute(Map.of(), new ToolCaller("player", other.toString())).join());
        assertTrue(port.asked.isEmpty());
    }

    @Test
    void answersWithAnErrorWhenPassesCannotBeRead() {
        FakePort failing = new FakePort() {
            @Override
            public CompletableFuture<Collection<MCPass>> passes(Account account) {
                return CompletableFuture.failedFuture(new IllegalStateException("storage"));
            }

            @Override
            public CompletableFuture<Collection<MCPassDefinition>> definitions() {
                throw new IllegalStateException("closed");
            }
        };
        failing.online.add(player);
        assertEquals(PassTools.READ_FAILED, new MyPassesTool(failing).execute(Map.of(), caller).join());
        assertEquals(PassTools.READ_FAILED, new PassDefinitionsTool(failing).execute(Map.of(), caller).join());
    }

    @Test
    void listsDefinitionsForAnyCaller() {
        assertEquals("This server defines no passes yet.",
            new PassDefinitionsTool(port).execute(Map.of(), UNREADABLE).join());
        port.definitions.add(new FakePort.Definition("season2"));
        port.definitions.add(new FakePort.Definition("season1"));
        assertEquals("Passes on this server (2): season1, season2",
            new PassDefinitionsTool(port).execute(Map.of(), UNREADABLE).join());
    }

    @Test
    void listsTheLevelPriceOfPassesThatSellLevels() {
        port.definitions.add(new FakePort.Definition("season1"));
        port.definitions.add(new MCPassDefinition() {
            @Override
            public String getId() {
                return "event";
            }

            @Override
            public String getHeadTexture() {
                return "";
            }

            @Override
            public String getCurrency() {
                return "star";
            }

            @Override
            public long getLevelCost() {
                return 25L;
            }

            @Override
            public int getMaxLevel() {
                return 50;
            }
        });
        assertEquals("Passes on this server (2): event, season1\n"
                + "- event sells levels for 25 star each, up to level 50 (buy with /pass unlock while it is active)",
            new PassDefinitionsTool(port).execute(Map.of(), UNREADABLE).join());
    }

    @Test
    void namesAreUniqueAndCategorized() {
        List<AgentTool> tools = PassTools.all(port);
        assertEquals(3, tools.stream().map(AgentTool::getName).distinct().count());
        tools.forEach(tool -> assertEquals(List.of(PassTools.CATEGORY_ID), tool.getCategories()));
    }
}
