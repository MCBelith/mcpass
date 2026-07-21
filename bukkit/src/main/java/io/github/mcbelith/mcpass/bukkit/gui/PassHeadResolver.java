package io.github.mcbelith.mcpass.bukkit.gui;

import io.github.mcbelith.mcpass.api.model.MCPassDefinition;
import io.github.mcbelith.mcpass.bukkit.util.SkullTextures;
import io.github.mcbelith.mcpass.common.MCPassProvider;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.SkullMeta;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Resolves the display head shown for a pass, reading its head texture from the
 * database pass definition rather than the removed {@code texture:} config
 * section.
 *
 * <p>Head textures live in the {@code mcpass_id} table as a Base64
 * profile-property value. A small RAM cache of pass id to texture is loaded once
 * at enable through {@link #reload(MCPassProvider)} and refreshed with
 * {@link #put(String, String)} whenever the editor saves a definition, so
 * rendering a menu never blocks on the database. A pass without a texture (or one
 * not yet cached) falls back to a plain Player Head.</p>
 */
public final class PassHeadResolver {

    /**
     * RAM cache of lower-cased pass id to its Base64 head texture.
     */
    private final Map<String, String> textureByPassId = new ConcurrentHashMap<>();

    /**
     * Reloads the cache from every stored pass definition. Runs asynchronously;
     * the cache is repopulated when the read completes.
     * @param provider The pass provider to read definitions from.
     */
    public void reload(MCPassProvider provider) {
        provider.getPassDefinitions().thenAccept(definitions -> {
            textureByPassId.clear();
            for (MCPassDefinition definition : definitions) {
                textureByPassId.put(definition.getId().toLowerCase(Locale.ROOT),
                    definition.getHeadTexture() == null ? "" : definition.getHeadTexture());
            }
        });
    }

    /**
     * Updates a single cached texture, used after the editor saves a definition
     * so the change is reflected without a full reload.
     * @param passId The pass id.
     * @param headTexture The Base64 head texture, or blank for a plain head.
     */
    public void put(String passId, String headTexture) {
        textureByPassId.put(passId.toLowerCase(Locale.ROOT), headTexture == null ? "" : headTexture);
    }

    /**
     * Builds the display head for a pass, applying its cached texture and the
     * given name and lore.
     * @param passId The pass id being rendered.
     * @param displayName The item display name.
     * @param lore The item lore lines.
     * @return The rendered Player Head item.
     */
    public ItemStack resolve(String passId, String displayName, List<String> lore) {
        ItemStack item = new ItemStack(Material.PLAYER_HEAD);
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            String texture = textureByPassId.get(passId.toLowerCase(Locale.ROOT));
            if (texture != null && !texture.isBlank() && meta instanceof SkullMeta skull) {
                SkullTextures.apply(skull, texture);
            }
            meta.setDisplayName(displayName);
            meta.setLore(lore);
            item.setItemMeta(meta);
        }
        return item;
    }
}
