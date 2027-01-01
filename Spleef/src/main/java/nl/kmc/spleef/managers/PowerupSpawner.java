package nl.kmc.spleef.managers;

import nl.kmc.spleef.SpleefPlugin;
import nl.kmc.spleef.models.Arena;
import org.bukkit.*;
import org.bukkit.entity.Item;
import org.bukkit.inventory.ItemStack;
import org.bukkit.scheduler.BukkitTask;

import java.util.HashSet;
import java.util.Random;
import java.util.Set;

/**
 * Periodically drops a stack of snowballs at a random spot on the
 * arena floor. Players walk over them to pick up; throwing knocks
 * other players around (via vanilla snowball knockback + custom
 * boost).
 *
 * <p>Dropped items are tagged with a metadata key so we know they're
 * Spleef powerups (vs random items dropped by players or anything
 * else in the world).
 */
public class PowerupSpawner {

    private final SpleefPlugin plugin;
    private BukkitTask spawnTask;
    private final Random rng = new Random();

    /** Tag on the drops that are a special powerup (everything except snowballs). */
    public static final String TYPE_KEY = "spleef_powerup";

    /** Item entity UUIDs that are powerups (for de-duping pickups). */
    private final Set<java.util.UUID> activePowerupIds = new HashSet<>();

    public PowerupSpawner(SpleefPlugin plugin) { this.plugin = plugin; }

    public void start(Arena arena) {
        if (!plugin.getConfig().getBoolean("powerups.enabled", true)) return;
        stop();

        int intervalSec = plugin.getConfig().getInt("powerups.interval-seconds", 25);
        spawnTask = Bukkit.getScheduler().runTaskTimer(plugin,
                () -> { if (plugin.getSpleefGameManagerV2() == null || !plugin.getSpleefGameManagerV2().isPaused()) spawnOne(arena); }, 100L, intervalSec * 20L);
    }

    public void stop() {
        if (spawnTask != null) { spawnTask.cancel(); spawnTask = null; }
        // Remove any active dropped powerups from the world
        for (var id : activePowerupIds) {
            var ent = Bukkit.getEntity(id);
            if (ent != null) ent.remove();
        }
        activePowerupIds.clear();
    }

    public boolean isPowerupItem(java.util.UUID itemUuid) {
        return activePowerupIds.contains(itemUuid);
    }

    public void unregisterPickedUp(java.util.UUID itemUuid) {
        activePowerupIds.remove(itemUuid);
    }

    // ----------------------------------------------------------------

    /** A weighted pick from `powerups.weights` (snowballs when nothing is configured). */
    private String pickKind() {
        var sec = plugin.getConfig().getConfigurationSection("powerups.weights");
        if (sec == null) return "snowballs";
        var weight = new java.util.LinkedHashMap<String, Integer>();
        for (String k : sec.getKeys(false)) weight.put(k.toLowerCase(java.util.Locale.ROOT), Math.max(0, sec.getInt(k)));
        for (String k : new String[]{"drill", "flame", "skates"}) weight.putIfAbsent(k, Math.max(0, plugin.getConfig().getInt("powerups.weights." + k)));   // a config from before they existed
        int total = weight.values().stream().mapToInt(Integer::intValue).sum();
        if (total <= 0) return "snowballs";
        int roll = rng.nextInt(total), sum = 0;
        for (var e : weight.entrySet()) {
            sum += e.getValue();
            if (roll < sum) return e.getKey();
        }
        return "snowballs";
    }

    private void spawnOne(Arena arena) {
        if (arena.getLayers().isEmpty() || arena.getWorld() == null) return;

        // Pick a random point on the floor — must still have a snow
        // block under it (don't drop into the void)
        var gm = plugin.getSpleefGameManagerV2();
        double highest = gm == null ? Double.MAX_VALUE : gm.highestPlayer();
        double free = plugin.getConfig().getDouble("powerups.min-player-distance", 4);
        int attempts = 0;
        while (attempts < 40) {
            var layer = arena.getLayers().get(rng.nextInt(arena.getLayers().size()));   // any floor, so powerups also lie on the lower ones
            int x = layer.getMinX() + rng.nextInt(layer.getMaxX() - layer.getMinX() + 1);
            int z = layer.getMinZ() + rng.nextInt(layer.getMaxZ() - layer.getMinZ() + 1);
            var blockBelow = arena.getWorld().getBlockAt(x, layer.getYLevel(), z);
            boolean tooHigh = layer.getYLevel() > highest;                                // a floor nobody can get to any more
            boolean gift = attempts < 10 && blockBelow.getLocation().add(0.5, 1, 0.5).getNearbyPlayers(free).stream().anyMatch(p -> !nl.kmc.core.Ghosts.isOut(p));
            if (tooHigh || gift || !plugin.getFloorManager().isFloorBlock(blockBelow)) {
                attempts++;
                continue;
            }

            String kind = pickKind();
            ItemStack stack;
            String label;
            switch (kind) {
                case "stamina"  -> { stack = new ItemStack(Material.COOKED_BEEF);  label = ChatColor.GREEN + "⚡ Stamina Refill"; }
                case "free_dig" -> { stack = new ItemStack(Material.GLOWSTONE_DUST); label = ChatColor.GOLD + "⛏ Free Dig"; }
                case "cross_shovel"  -> { stack = new ItemStack(Material.GOLDEN_SHOVEL);    label = ChatColor.GOLD + "⛏ + Shovel"; }
                case "line_shovel"   -> { stack = new ItemStack(Material.IRON_SHOVEL);    label = ChatColor.YELLOW + "⛏ Line Shovel"; }
                case "square_shovel" -> { stack = new ItemStack(Material.NETHERITE_SHOVEL); label = ChatColor.DARK_PURPLE + "⛏ 3x3 Shovel"; }
                case "speed"    -> { stack = new ItemStack(Material.SUGAR);        label = ChatColor.AQUA + "Speed"; }
                case "jump"     -> { stack = new ItemStack(Material.RABBIT_FOOT);  label = ChatColor.LIGHT_PURPLE + "Leap"; }
                case "drill"    -> { stack = new ItemStack(Material.LIGHTNING_ROD); label = ChatColor.AQUA + "⛏ Ice Drill"; }
                case "flame"    -> { stack = new ItemStack(Material.BLAZE_ROD);    label = ChatColor.GOLD + "🔥 Flamethrower"; }
                case "skates"   -> { stack = new ItemStack(Material.IRON_BOOTS);   label = ChatColor.WHITE + "⛸ Skates"; }
                case "bomb"     -> { stack = new ItemStack(Material.TNT);          label = ChatColor.RED + "\uD83D\uDCA3 Floor Bomb"; }
                default -> {
                    int snowballCount = plugin.getConfig().getInt("powerups.snowball-count", 4);
                    stack = new ItemStack(Material.SNOWBALL, snowballCount);
                    label = ChatColor.AQUA + "❄ Snowballs ❄";
                    kind = "snowballs";
                }
            }

            Location dropLoc = new Location(arena.getWorld(),
                    x + 0.5, layer.getYLevel() + 1.2, z + 0.5);
            Item entity = arena.getWorld().dropItem(dropLoc, stack);
            entity.setVelocity(new org.bukkit.util.Vector(0, 0.1, 0));
            entity.setUnlimitedLifetime(true);
            entity.setGlowing(true);
            entity.setCustomName(label);
            entity.setCustomNameVisible(true);
            if (!kind.equals("snowballs"))
                entity.getPersistentDataContainer().set(new NamespacedKey(plugin, TYPE_KEY),
                        org.bukkit.persistence.PersistentDataType.STRING, kind);

            activePowerupIds.add(entity.getUniqueId());

            // Sound + particle for everyone in the arena
            arena.getWorld().spawnParticle(Particle.SNOWFLAKE, dropLoc, 20,
                    0.5, 0.5, 0.5, 0.05);
            for (var p : arena.getWorld().getPlayers()) {
                p.playSound(p.getLocation(), Sound.BLOCK_NOTE_BLOCK_BELL, 0.5f, 1.5f);
            }
            return;
        }
    }
}
