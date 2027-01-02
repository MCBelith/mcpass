package io.github.mcbelith.mcpass.bukkit;

import io.github.mcbelith.mcpass.bukkit.commands.PassPermissions;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.java.JavaPlugin;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.InputStreamReader;
import java.lang.reflect.Modifier;
import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Checks the resources of the universal jar against the code it ships with.
 */
class PluginDescriptorTest {

    private final YamlConfiguration descriptor = load("/plugin.yml");

    @Test
    @DisplayName("The main class is a concrete JavaPlugin")
    void mainClass() throws ClassNotFoundException {
        // Not initialized: MCLibs, which it uses, is not on this class path.
        Class<?> main = Class.forName(descriptor.getString("main"), false, getClass().getClassLoader());

        assertTrue(JavaPlugin.class.isAssignableFrom(main));
        assertFalse(Modifier.isAbstract(main.getModifiers()));
        assertTrue(descriptor.getBoolean("folia-supported"));
    }

    @Test
    @DisplayName("Only MCLibs is required")
    void dependencies() {
        assertEquals(List.of("MCLibs"), descriptor.getStringList("depend"));
        assertEquals(List.of("MCAgents", "MCEconomy", "MCMultiverse", "MCRealm"),
            descriptor.getStringList("softdepend"));
    }

    @Test
    @DisplayName("Every permission node the commands check is declared for operators")
    void permissionNodes() {
        for (String node : List.of(PassPermissions.ADMIN, PassPermissions.EDITOR, PassPermissions.CREATE,
                PassPermissions.VERSION, PassPermissions.GET_ANY, PassPermissions.GRANT, PassPermissions.POINTS,
                PassPermissions.RENAME, PassPermissions.CAPTURE, PassPermissions.COST, PassPermissions.SEASON,
                PassPermissions.DELETE, "mcpass.tool.mcpass_give_pass", "mcpass.tool.mcpass_give_points",
                "mcpass.tool.mcpass_create_pass", "mcpass.tool.mcpass_edit_pass",
                "mcpass.tool.mcpass_add_rewards", "mcpass.tool.mcpass_list_reward_items",
                "mcpass.tool.mcpass_edit_reward", "mcpass.tool.mcpass_delete_pass")) {
            assertEquals("op", descriptor.getString("permissions." + node + ".default"), node);
        }
    }

    private static YamlConfiguration load(String resource) {
        return YamlConfiguration.loadConfiguration(new InputStreamReader(
            PluginDescriptorTest.class.getResourceAsStream(resource), StandardCharsets.UTF_8));
    }
}
