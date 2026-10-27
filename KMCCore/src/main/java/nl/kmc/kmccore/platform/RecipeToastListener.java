package nl.kmc.kmccore.platform;

import nl.kmc.kmccore.KMCCore;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerRecipeDiscoverEvent;

/**
 * No "new recipes unlocked" toast for anybody: picking something up does not pop a recipe notification over the
 * game. Crafting itself is untouched (every recipe can still be crafted; only the unlocking and its toast are gone).
 */
public final class RecipeToastListener implements Listener {

    private final KMCCore plugin;

    public RecipeToastListener(KMCCore plugin) { this.plugin = plugin; }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onDiscover(PlayerRecipeDiscoverEvent e) {
        if (plugin.getConfig().getBoolean("recipes.block-unlock-toasts", true)) e.setCancelled(true);
    }
}
