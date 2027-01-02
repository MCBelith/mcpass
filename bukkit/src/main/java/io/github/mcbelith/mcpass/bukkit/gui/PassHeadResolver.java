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

    private final Map<String, String> nameByPassId = new ConcurrentHashMap<>();

    /**
     * Reads every texture and name again. The menus change when the read completes.
     * @param passes The MCPass API.
     * @return A future that completes when read.
     */
    public CompletableFuture<Void> reload(MCPassProvider passes) {
        return passes.getPassDefinitions().thenAccept(definitions -> {
            textureByPassId.clear();
            nameByPassId.clear();
            for (MCPassDefinition definition : definitions) {
                put(definition.getId(), definition.getHeadTexture());
                if (!definition.getName().equals(definition.getId())) {
                    rename(definition.getId(), definition.getName());
                }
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
     * Sets the display name of one pass.
     * @param passId The pass id.
     * @param name The name.
     */
    public void rename(String passId, String name) {
        nameByPassId.put(passId.toLowerCase(Locale.ROOT), name);
    }

    /**
     * Forgets a deleted pass.
     * @param passId The pass id.
     */
    public void remove(String passId) {
        textureByPassId.remove(passId.toLowerCase(Locale.ROOT));
        nameByPassId.remove(passId.toLowerCase(Locale.ROOT));
    }

    /** {@return the id of every pass, in order} */
    public List<String> ids() {
        return textureByPassId.keySet().stream().sorted().toList();
    }

    /**
     * Writes the name players see for a pass.
     * @param passId The pass id.
     * @return Its display name, or the id as a title when it has none.
     */
    public String title(String passId) {
        String name = nameByPassId.get(passId.toLowerCase(Locale.ROOT));
        return name != null ? name : GuiItems.title(passId);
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
