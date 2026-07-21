package io.github.mcbelith.mcpass.bukkit.gui;

import io.github.mcbelith.mcpass.bukkit.util.SkullTextures;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.SkullMeta;
import org.bukkit.plugin.Plugin;

import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Parses the {@code texture:} section of {@code config.yml} and resolves the
 * display item for a pass.
 *
 * <p>The config format is:</p>
 * <pre>
 * texture:
 *   {custom_key}:
 *     name: "pass_id"
 *     custom_model_id: ""
 *     head_custom_texture: ""
 * </pre>
 *
 * <p>Resolution for a pass id follows a strict order:</p>
 * <ol>
 *   <li>If {@code custom_model_id} is set and a valid integer, apply it as the
 *       item's {@code CustomModelData}.</li>
 *   <li>Otherwise, if {@code head_custom_texture} is set, apply that Base64
 *       value as the texture of a Player Head.</li>
 *   <li>Otherwise, fall back to a plain Player Head.</li>
 * </ol>
 */
public final class PassTextureConfig {

    /**
     * Parsed texture definition for one pass id.
     * @param customModelId The custom model data, or null when unset.
     * @param headTexture The Base64 head texture, or null when unset.
     */
    private record TextureDef(Integer customModelId, String headTexture) {
    }

    /**
     * Map of lower-cased pass id to its texture definition.
     */
    private final Map<String, TextureDef> byPassId;

    /**
     * @param byPassId The parsed definitions.
     */
    private PassTextureConfig(Map<String, TextureDef> byPassId) {
        this.byPassId = byPassId;
    }

    /**
     * Parses the given {@code texture} configuration section. Entries whose
     * {@code name} is missing are skipped.
     * @param textureSection The {@code texture} section, or null when absent.
     * @return The parsed texture config (possibly empty).
     */
    public static PassTextureConfig parse(ConfigurationSection textureSection) {
        Map<String, TextureDef> map = new HashMap<>();
        if (textureSection != null) {
            for (String key : textureSection.getKeys(false)) {
                ConfigurationSection entry = textureSection.getConfigurationSection(key);
                if (entry == null) {
                    continue;
                }
                String name = entry.getString("name");
                if (name == null || name.isBlank()) {
                    continue;
                }
                Integer modelId = parseModelId(entry.getString("custom_model_id"));
                String head = blankToNull(entry.getString("head_custom_texture"));
                map.put(name.toLowerCase(Locale.ROOT), new TextureDef(modelId, head));
            }
        }
        return new PassTextureConfig(map);
    }

    /**
     * Resolves the display item for a pass, applying the configured texture and
     * the given name and lore.
     * @param plugin The owning plugin (for warnings).
     * @param passId The pass id being rendered.
     * @param displayName The item display name.
     * @param lore The item lore lines.
     * @return The rendered Player Head item.
     */
    public ItemStack resolve(Plugin plugin, String passId, String displayName, List<String> lore) {
        ItemStack item = new ItemStack(Material.PLAYER_HEAD);
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            TextureDef def = byPassId.get(passId.toLowerCase(Locale.ROOT));
            if (def != null && def.customModelId() != null) {
                // 1) custom_model_id wins when present and valid.
                meta.setCustomModelData(def.customModelId());
            } else if (def != null && def.headTexture() != null && meta instanceof SkullMeta skull) {
                // 2) otherwise a Base64 head texture, if configured.
                SkullTextures.apply(skull, def.headTexture());
            }
            // 3) otherwise the plain Player Head is left as-is.
            meta.setDisplayName(displayName);
            meta.setLore(lore);
            item.setItemMeta(meta);
        }
        return item;
    }

    /**
     * Parses a custom model id, treating blank or non-numeric values as unset.
     * @param raw The raw config value.
     * @return The parsed id, or null when unset or invalid.
     */
    private static Integer parseModelId(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        try {
            return Integer.parseInt(raw.trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    /**
     * Maps a blank string to null.
     * @param value The value.
     * @return The value, or null when null or blank.
     */
    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value;
    }
}
