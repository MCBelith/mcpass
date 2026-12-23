package io.github.mcbelith.mcpass.bukkit.gui;

import io.github.mcbelith.mcpass.api.model.MCPassDefinition;
import io.github.mcbelith.mcpass.common.MCPassProvider;
import io.github.mcengine.mclibs.bukkit.item.SkullTextures;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Builds the head a menu shows for a pass. It keeps every pass's texture in
 * memory, so that drawing a menu reads nothing from storage.
 */
public final class PassHeadResolver {

    private final Map<String, String> textureByPassId = new ConcurrentHashMap<>();

    /**
     * Reads every texture again. The menus change when the read completes.
     * @param passes The pass storage facade.
     * @return A future that completes when read.
     */
    public CompletableFuture<Void> reload(MCPassProvider passes) {
        return passes.getPassDefinitions().thenAccept(definitions -> {
            textureByPassId.clear();
            for (MCPassDefinition definition : definitions) {
                put(definition.getId(), definition.getHeadTexture());
            }
        });
    }

    /**
     * Sets the texture of one pass.
     * @param passId The pass id.
     * @param headTexture The Base64 texture value, null or blank for a plain head.
     */
    public void put(String passId, String headTexture) {
        textureByPassId.put(passId.toLowerCase(Locale.ROOT), headTexture == null ? "" : headTexture);
    }

    /**
     * Builds the head of a pass, plain when the pass has no texture.
     * @param passId The pass id.
     * @param displayName The display name.
     * @param lore The lore lines.
     * @return The head.
     */
    public ItemStack resolve(String passId, String displayName, List<String> lore) {
        ItemStack head = SkullTextures.createHead(textureByPassId.getOrDefault(passId.toLowerCase(Locale.ROOT), ""));
        ItemMeta meta = head.getItemMeta();
        if (meta != null) {
            meta.setDisplayName(displayName);
            meta.setLore(lore);
            head.setItemMeta(meta);
        }
        return head;
    }
}
