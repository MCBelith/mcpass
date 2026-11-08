package io.github.mcbelith.mcpass.tools;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MCAgentsToolAdapterTest {

    /** Stands in for MCAgents' AITool interface. */
    public interface FakeAITool {
        String getName();

        String getDescription();

        String getParametersJsonSchema();

        List<String> getCategories();

        CompletableFuture<String> execute(Map<String, Object> arguments, Object account);
    }

    /** Stands in for MCAgents' AIAccount record. */
    public record FakeAccount(String accountType, String accountUuid) {
    }

    @Test
    void forwardsEveryCallAndReadsTheAccount() {
        FakePort port = new FakePort();
        UUID player = UUID.randomUUID();
        port.online.add(player);
        FakeAITool proxy = (FakeAITool) MCAgentsToolAdapter.create(FakeAITool.class, new MyPassesTool(port));

        assertEquals(MyPassesTool.NAME, proxy.getName());
        assertEquals(PassTools.CATEGORIES, proxy.getCategories());
        assertEquals(PassTools.NO_ARGUMENTS, proxy.getParametersJsonSchema());
        assertEquals("You own no passes yet.",
            proxy.execute(Map.of(), new FakeAccount("player", player.toString())).join());
        assertEquals(PassTools.NOT_A_PLAYER, proxy.execute(Map.of(), "junk").join());
        assertTrue(proxy.toString().contains(MyPassesTool.NAME));
    }

    @Test
    void refusesALoaderWithoutMCAgents() {
        assertThrows(ClassNotFoundException.class,
            () -> MCAgentsToolAdapter.loadToolInterface(new ClassLoader(getClass().getClassLoader()) { }));
    }
}
