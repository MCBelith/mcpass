package io.github.mcbelith.mcpass.tools;

import io.github.mcengine.mclibs.api.agent.AgentTool;
import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Locks the permission node of every tool to what {@code plugin.yml} declares.
 */
class ToolPermissionTest {

    @Test
    void registeredToolsKeepTheirNodes() {
        assertEquals(Map.of(
                "mcpass_get_my_passes", "mcpass.tool.mcpass_get_my_passes",
                "mcpass_get_my_active_pass", "mcpass.tool.mcpass_get_my_active_pass",
                "mcpass_list_passes", "mcpass.tool.mcpass_list_passes"),
            PassTools.all(new FakePort()).stream()
                .collect(Collectors.toMap(AgentTool::getName, AgentTool::getPermission)));
    }
}
