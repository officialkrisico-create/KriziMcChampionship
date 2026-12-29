package nl.kmc.adventure.managers;

import io.papermc.paper.registry.RegistryAccess;
import io.papermc.paper.registry.RegistryKey;
import nl.kmc.adventure.AdventureEscapePlugin;
import nl.kmc.adventure.models.EffectBlock;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Sound;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

import java.util.*;

/**
 * Reads all effect-block definitions from config and applies them
 * when a player walks over a matching block.
 *
 * <p><b>Paper 1.21 compatibility:</b> Uses Paper's {@link RegistryAccess}
 * for all Sound/Enchantment/PotionEffectType lookups. This avoids both
 * the {@code IncompatibleClassChangeError} on {@code Sound.valueOf} and
 * the deprecation warnings on static enum fields like
 * {@code Enchantment.DEPTH_STRIDER}.
 */
public class EffectBlockManager {

    private final AdventureEscapePlugin plugin;

    /** Lookup: Material → EffectBlock (O(1) match on each player step). */
    private final Map<Material, EffectBlock> byMaterial = new HashMap<>();

    public EffectBlockManager(AdventureEscapePlugin plugin) {
        this.plugin = plugin;
        load();
    }

    // ----------------------------------------------------------------
    // Loading
    // ----------------------------------------------------------------

    public void load() {
        byMaterial.clear();
        ConfigurationSection sec = plugin.getConfig().getConfigurationSection("effect-blocks");
        if (sec == null) {
            plugin.getLogger().warning("No effect-blocks in config!");
            return;
        }

        for (String id : sec.getKeys(false)) {
            ConfigurationSection b = sec.getConfigurationSection(id);
            if (b == null) continue;

            Material mat = Material.matchMaterial(b.getString("material", "STONE"));
            if (mat == null) {
                plugin.getLogger().warning("Invalid material for effect block " + id);
                continue;
            }

            int duration = b.getInt("duration", 5);

            List<Map<String, Object>> effects = new ArrayList<>();
            List<Map<?, ?>> rawEffects = b.getMapList("effects");
            for (Map<?, ?> m : rawEffects) {
                Map<String, Object> entry = new HashMap<>();
                entry.put("type", String.valueOf(m.get("type")));
                entry.put("amplifier", m.get("amplifier") instanceof Number n ? n.intValue() : 0);
                effects.add(entry);
            }

            List<String> equipment = b.getStringList("equipment");
            String message = b.getString("message", "");

            Sound sound = null;
            String soundName = b.getString("sound");
            if (soundName != null && !soundName.isBlank()) {
                sound = resolveSound(soundName);
                if (sound == null) {
                    plugin.getLogger().warning("Unknown sound '" + soundName
                            + "' for effect block " + id + " — no sound will play.");
                }
            }

            byMaterial.put(mat, new EffectBlock(id, mat, duration, effects, equipment, message, sound,
                    b.getDouble("launch.forward", 0), b.getDouble("launch.up", 0)));
        }

        plugin.getLogger().info("Loaded " + byMaterial.size() + " effect blocks.");
    }

    // ----------------------------------------------------------------
    // Registry lookup helpers — non-deprecated Paper 1.21 API
    // ----------------------------------------------------------------

    private Sound resolveSound(String raw) {
        return nl.kmc.game.api.GameSfx.lookupVanillaSound(raw);
    }

    private Enchantment lookupEnchantment(String id) {
        try {
            return RegistryAccess.registryAccess()
                    .getRegistry(RegistryKey.ENCHANTMENT)
                    .get(NamespacedKey.minecraft(id));
        } catch (Exception e) {
            return null;
        }
    }

    private PotionEffectType lookupEffect(String id) {
        try {
            return RegistryAccess.registryAccess()
                    .getRegistry(RegistryKey.MOB_EFFECT)
                    .get(NamespacedKey.minecraft(id));
        } catch (Exception e) {
            return null;
        }
    }

    // ----------------------------------------------------------------
    // Query
    // ----------------------------------------------------------------

    public EffectBlock getForMaterial(Material mat) { return byMaterial.get(mat); }

    // ----------------------------------------------------------------
    // Application
    // ----------------------------------------------------------------

    public void apply(Player player, EffectBlock eb) {
        int ticks = eb.getDurationSeconds() * 20;

        for (Map<String, Object> effectDef : eb.getEffects()) {
            PotionEffectType type = mapEffectType(String.valueOf(effectDef.get("type")));
            if (type == null) continue;
            int amplifier = (int) effectDef.getOrDefault("amplifier", 0);
            player.addPotionEffect(new PotionEffect(type, ticks, amplifier, true, true, true));
        }

        for (String key : eb.getEquipment()) applyEquipment(player, key);

        if (eb.launches()) {
            double[] v = nl.kmc.adventure.models.Launch.velocity(player.getLocation().getYaw(), eb.getLaunchForward(), eb.getLaunchUp());
            player.setVelocity(new org.bukkit.util.Vector(v[0], v[1], v[2]));
            player.getWorld().spawnParticle(org.bukkit.Particle.CLOUD, player.getLocation(), 12, 0.3, 0.1, 0.3, 0.05);
        }

        if (eb.getMessage() != null && !eb.getMessage().isBlank()) {
            player.sendActionBar(net.kyori.adventure.text.Component.text(
                    org.bukkit.ChatColor.translateAlternateColorCodes('&', eb.getMessage())));
        }

        if (eb.getSound() != null) {
            player.playSound(player.getLocation(), eb.getSound(), 1.0f, 1.0f);
        }
    }

    /**
     * A checkpoint wipes what the effect blocks gave: their potion effects, the elytra with its rockets and the
     * special boots (the team boots come back). Effects that did not come from an effect block stay.
     */
    public void clearTemporary(Player player) {
        if (player == null) return;
        for (EffectBlock eb : byMaterial.values()) {
            for (Map<String, Object> def : eb.getEffects()) {
                PotionEffectType type = mapEffectType(String.valueOf(def.get("type")));
                if (type != null) player.removePotionEffect(type);
            }
        }
        var inv = player.getInventory();
        if (inv.getChestplate() != null && inv.getChestplate().getType() == Material.ELYTRA) {
            inv.setChestplate(null);
            player.setGliding(false);
        }
        inv.remove(Material.FIREWORK_ROCKET);
        inv.remove(Material.TRIDENT);
        var boots = inv.getBoots();
        if (boots == null || !nl.kmc.kmccore.util.TeamArmor.isTeamArmor(plugin.getKmcCore(), boots)) {
            try { nl.kmc.kmccore.util.TeamArmor.applyBoots(player); } catch (Throwable ignored) { }
        }
    }

    /** Maps friendly config keys (speed, jump, ...) to vanilla ids, then registry-looks up. */
    private PotionEffectType mapEffectType(String key) {
        if (key == null) return null;
        String mcId = switch (key.toLowerCase()) {
            case "speed"        -> "speed";
            case "jump"         -> "jump_boost";
            case "haste"        -> "haste";
            case "strength"     -> "strength";
            case "regen"        -> "regeneration";
            case "dolphin"      -> "dolphins_grace";
            case "night_vision" -> "night_vision";
            case "slow_fall"    -> "slow_falling";
            case "levitation"   -> "levitation";
            case "fire_res"     -> "fire_resistance";
            case "water_breath" -> "water_breathing";
            case "invisibility" -> "invisibility";
            // Accept vanilla names directly too
            default             -> key.toLowerCase().replace('.', '_');
        };
        return lookupEffect(mcId);
    }

    private void applyEquipment(Player player, String key) {
        switch (key.toLowerCase()) {
            case "elytra" -> player.getInventory().setChestplate(new ItemStack(Material.ELYTRA));
            case "trident" -> {
                if (player.getInventory().contains(Material.TRIDENT)) return;
                ItemStack trident = new ItemStack(Material.TRIDENT);
                Enchantment riptide = lookupEnchantment("riptide");
                trident.editMeta(m -> { if (riptide != null) m.addEnchant(riptide, 3, true); m.setUnbreakable(true); });
                player.getInventory().setItem(0, trident);
                player.getInventory().setHeldItemSlot(0);
            }
            case "elytra_rocket" -> {
                player.getInventory().setChestplate(new ItemStack(Material.ELYTRA));
                player.getInventory().remove(Material.FIREWORK_ROCKET);       // walking over it twice is not ten rockets
                player.getInventory().setItem(0, new ItemStack(Material.FIREWORK_ROCKET, 5));
                player.getInventory().setHeldItemSlot(0);
            }
            case "depth_strider_boots" -> {
                ItemStack boots = new ItemStack(Material.DIAMOND_BOOTS);
                ItemMeta meta = boots.getItemMeta();
                Enchantment ds = lookupEnchantment("depth_strider");
                if (ds != null && meta != null) meta.addEnchant(ds, 3, true);
                if (meta != null) boots.setItemMeta(meta);
                player.getInventory().setBoots(boots);
            }
            case "feather_boots" -> {
                ItemStack boots = new ItemStack(Material.LEATHER_BOOTS);
                ItemMeta meta = boots.getItemMeta();
                Enchantment ff = lookupEnchantment("feather_falling");
                if (ff != null && meta != null) meta.addEnchant(ff, 4, true);
                if (meta != null) boots.setItemMeta(meta);
                player.getInventory().setBoots(boots);
            }
        }
    }
}