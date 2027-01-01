package nl.kmc.kmccore.achievements;

import com.destroystokyo.paper.event.player.PlayerAdvancementCriterionGrantEvent;
import nl.kmc.kmccore.KMCCore;
import org.bukkit.Bukkit;
import org.bukkit.advancement.Advancement;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

/**
 * Keeps the normal Minecraft advancements out of a tournament: nothing from the vanilla namespace is ever
 * granted, so no toast pops up and nothing is announced; only the KMC achievements show. Recipe unlocks
 * are left alone (they are how the recipe book works).
 *
 * <p>The vanilla <em>tabs</em> in the advancement screen go at once with {@link #hideNow()}, every time the server starts. As a second
 * lock they are also switched off in spigot.yml. {@link #writeSnippet()} writes the exact lines to paste there, and {@link #applyToSpigot()} puts them into
 * spigot.yml itself (a backup first; one restart is needed for it to take effect).
 */
public final class VanillaAdvancements implements Listener {

    private final KMCCore plugin;

    public VanillaAdvancements(KMCCore plugin) { this.plugin = plugin; }

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void onGrant(PlayerAdvancementCriterionGrantEvent e) {
        if (!plugin.getConfig().getBoolean("achievements.block-vanilla-advancements", true)) return;
        var key = e.getAdvancement().getKey();
        if (!"minecraft".equals(key.getNamespace())) return;
        if (key.getKey().startsWith("recipes/")) return;
        e.setCancelled(true);
    }

    /** Takes the vanilla tabs off the advancement screen of the running server. */
    public void hideNow() {
        int n = nl.kmc.stats.achievement.AdvancementToasts.takeOffScreen(k -> k.startsWith("minecraft:") && !k.startsWith("minecraft:recipes/"));
        if (n > 0) plugin.getLogger().info("[Achievements] " + n + " vanilla advancements taken off the screen.");
    }

    /** /minecraft:reload brings them back. */
    @EventHandler
    public void onReload(io.papermc.paper.event.server.ServerResourcesReloadedEvent e) {
        if (plugin.getConfig().getBoolean("achievements.hide-vanilla-tabs", true)) hideNow();
    }

    private List<String> vanillaKeys() {
        List<String> keys = new ArrayList<>();
        for (Iterator<Advancement> it = Bukkit.advancementIterator(); it.hasNext(); ) {
            var k = it.next().getKey();
            if ("minecraft".equals(k.getNamespace()) && !k.getKey().startsWith("recipes/")) keys.add(k.toString());
        }
        java.util.Collections.sort(keys);
        return keys;
    }

    /**
     * Adds every vanilla advancement to {@code advancements.disabled} in spigot.yml, so the vanilla tabs are gone after the
     * next restart. The old file is kept as {@code spigot.yml.kmc-backup}; entries that are already there stay. Does nothing
     * when everything is disabled already.
     *
     * @return a message for the console / admin, or null when nothing had to change
     */
    public String applyToSpigot() {
        try {
            File server = plugin.getDataFolder().getAbsoluteFile().getParentFile().getParentFile();
            File spigot = new File(server, "spigot.yml");
            if (!spigot.isFile()) spigot = new File(new File(server, "config"), "spigot.yml");
            if (!spigot.isFile()) return "spigot.yml not found next to the plugins folder: paste plugins/KMCCore/vanilla-advancements.yml into it yourself";
            List<String> keys = vanillaKeys();
            if (keys.isEmpty()) return null;
            var y = org.bukkit.configuration.file.YamlConfiguration.loadConfiguration(spigot);
            List<String> disabled = new ArrayList<>(y.getStringList("advancements.disabled"));
            int before = disabled.size();
            for (String k : keys) if (!disabled.contains(k)) disabled.add(k);
            if (disabled.size() == before) return null;
            Files.copy(spigot.toPath(), new File(spigot.getParentFile(), "spigot.yml.kmc-backup").toPath(),
                    java.nio.file.StandardCopyOption.REPLACE_EXISTING);
            y.set("advancements.disabled", disabled);
            y.save(spigot);
            return "The vanilla advancement tabs were added to spigot.yml (backup: spigot.yml.kmc-backup). They are already gone from the screen.";
        } catch (IOException | RuntimeException e) {
            return "Could not update spigot.yml: " + e.getMessage();
        }
    }

    /** Writes {@code plugins/KMCCore/vanilla-advancements.yml}: the block for spigot.yml that hides the vanilla tabs. */
    public void writeSnippet() {
        try {
            List<String> keys = new ArrayList<>();
            for (Iterator<Advancement> it = Bukkit.advancementIterator(); it.hasNext(); ) {
                var k = it.next().getKey();
                if ("minecraft".equals(k.getNamespace()) && !k.getKey().startsWith("recipes/")) keys.add(k.toString());
            }
            if (keys.isEmpty()) return;
            java.util.Collections.sort(keys);
            StringBuilder sb = new StringBuilder();
            sb.append("# Paste this under \"advancements:\" in spigot.yml (replace \"disabled:\"), then restart the server.\n");
            sb.append("# It removes the vanilla advancement tabs, so only the KMC tabs are left. Generated by KMCCore.\n");
            sb.append("advancements:\n  disable-saving: false\n  disabled:\n");
            for (String k : keys) sb.append("  - ").append(k).append('\n');
            Files.writeString(new File(plugin.getDataFolder(), "vanilla-advancements.yml").toPath(), sb.toString());
        } catch (IOException | RuntimeException e) {
            plugin.getLogger().fine("Could not write vanilla-advancements.yml: " + e.getMessage());
        }
    }
}
