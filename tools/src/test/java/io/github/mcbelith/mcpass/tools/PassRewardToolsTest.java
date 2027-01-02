package io.github.mcbelith.mcpass.tools;

import com.google.gson.JsonParser;
import io.github.mcengine.mclibs.api.agent.AgentTool;
import io.github.mcengine.mclibs.api.agent.ToolCaller;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** What the reward tools hand on, and which ones a person confirms. */
class PassRewardToolsTest {

    private static final UUID PLAYER = new UUID(0, 1);

    private final List<String> asked = new ArrayList<>();
    private final List<AgentTool> tools = PassRewardTools.all((PassRewardPort) Proxy.newProxyInstance(
        getClass().getClassLoader(), new Class<?>[] {PassRewardPort.class}, (proxy, method, arguments) -> {
            asked.add(method.getName() + Arrays.toString(arguments));
            return CompletableFuture.completedFuture("ok");
        }));

    @Test
    void onlyReadingNeedsNoConfirmation() {
        assertEquals(List.of("mcpass_list_reward_items", "mcpass_read_pass"), tools.stream().filter(tool -> !tool.needsConfirmation())
            .map(AgentTool::getName).toList());
        for (AgentTool tool : tools) {
            assertEquals("mcpass.tool." + tool.getName(), tool.getPermission());
            assertTrue(JsonParser.parseString(tool.getParametersJsonSchema()).isJsonObject(), tool.getName());
        }
    }

    @Test
    void argumentsReachTheServer() {
        call("mcpass_create_pass", Map.of("pass", "gold", "ends", "30d", "name", " ", "from_inventory", true));
        call("mcpass_read_pass", Map.of("pass", "gold"));
        call("mcpass_edit_pass", Map.of("pass", "gold", "cost", "free"));
        call("mcpass_add_rewards", Map.of("pass", "gold"));
        call("mcpass_edit_reward", Map.of("pass", "gold", "page", 2, "numbers", "10,12", "item", "hand"));
        call("mcpass_delete_pass", Map.of("pass", "gold"));
        call("mcpass_unlock_reward", Map.of("number", 44));
        assertEquals(List.of("create[" + PLAYER + ", gold, {ends=30d}, true, []]", "read[" + PLAYER + ", gold, 1]",
            "edit[gold, {cost=free}]", "capture[" + PLAYER + ", gold, 0]",
            "editReward[" + PLAYER + ", gold, 2, 10,12, , hand]", "delete[gold]", "unlock[" + PLAYER + ", 1, 44]"), asked);
    }

    @Test
    void rewardsAreNamedAsAListOrAText() {
        call("mcpass_add_rewards", Map.of("pass", "gold", "items", List.of("44=diamond:5", " mcbackpack:backpack_27 "),
            "cost", "points:5"));
        call("mcpass_add_rewards", Map.of("pass", "gold", "page", 2, "items", "diamond:5, emerald"));
        call("mcpass_add_rewards", Map.of("pass", "gold", "items", "bow[enchantments={power:1,flame:1}]"));
        call("mcpass_list_reward_items", Map.of());
        assertEquals(List.of("add[" + PLAYER + ", gold, 0, [44=diamond:5, mcbackpack:backpack_27], points:5]",
            "add[" + PLAYER + ", gold, 2, [diamond:5, emerald], ]",
            "add[" + PLAYER + ", gold, 0, [bow[enchantments={power:1,flame:1}]], ]", "listItems[" + PLAYER + "]"), asked);
    }

    private void call(String name, Map<String, Object> arguments) {
        AgentTool tool = tools.stream().filter(each -> each.getName().equals(name)).findFirst().orElseThrow();
        assertEquals("ok", tool.execute(arguments, new ToolCaller("player", PLAYER.toString())).join());
    }
}
