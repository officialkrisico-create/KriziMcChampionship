package nl.kmc.quake.managers;

import nl.kmc.quake.QuakeCraftPlugin;
import nl.kmc.quake.models.PowerupType;
import nl.kmc.quake.util.WeaponFactory;
import org.bukkit.*;
import org.bukkit.entity.Item;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.scheduler.BukkitTask;

import java.util.*;

/**
 * Spawns powerups at configured arena locations on a timer; {@link SpawnPlan} decides where and what.
 * A place lights up in the colour of the rarity a few seconds before something appears there.
 *
 * <p>Powerups are placed as floating Item entities. When picked up,
 * the listener checks the NBT tag to determine the powerup type and
 * applies it to the player.
 *
 * <p>Each location holds at most one powerup at a time. Unclaimed
 * powerups despawn after a configured duration.
 */
public class PowerupSpawner {

    public static final String SPAWNER_KEY = "quake_powerup_spawn";

    private final QuakeCraftPlugin plugin;
    private final Random random = new Random();

    /** Tracks which locations currently have a live powerup item. */
    private final Map<String, Item> activeAt = new HashMap<>();
    /** Every place gets a turn once per interval, so more places means more powerups. */
    private SpawnPlan<PowerupType> plan;
    private BukkitTask loop;
    private long clock;
    private double turnEvery, nextTurn;
    private int turnsDone;

    /** A powerup that is about to appear. */
    private static final class Coming { String place; PowerupType type; long at; int waited; }
    private final List<Coming> coming = new ArrayList<>();

    public PowerupSpawner(QuakeCraftPlugin plugin) { this.plugin = plugin; }

    private static final int STEP = 5;

    public void start() {
        stop();
        var cfg = plugin.getConfig();
        var locations = plugin.getArenaManager().getPowerupLocations();
        List<SpawnPlan.Place> places = new ArrayList<>();
        locations.forEach((id, l) -> places.add(new SpawnPlan.Place(id, l.getX(), l.getY(), l.getZ())));
        List<SpawnPlan.Kind<PowerupType>> kinds = new ArrayList<>();
        var weights = cfg.getConfigurationSection("powerup-spawning.weights");
        if (weights != null) for (String key : weights.getKeys(false)) {
            PowerupType type = PowerupType.fromConfigKey(key);
            if (type == null) { plugin.getLogger().warning("powerup-spawning.weights: onbekende powerup '" + key + "'"); continue; }
            int value = value(rarity(type));
            kinds.add(new SpawnPlan.Kind<>(type, weights.getInt(key, 0), value, value < 4));
        }
        if (places.isEmpty() || kinds.isEmpty()) return;
        plan = new SpawnPlan<>(places, kinds, random);
        clock = 0;
        turnsDone = 0;
        turnEvery = Math.max(20.0, 20.0 * cfg.getInt("powerup-spawning.interval-seconds", 30)) / places.size();
        nextTurn = Math.max(0, cfg.getInt("powerup-spawning.first-after-seconds", 5)) * 20.0;
        loop = Bukkit.getScheduler().runTaskTimer(plugin, this::tick, STEP, STEP);
        plugin.getLogger().info("Powerups: " + places.size() + " locaties, elk een beurt per " + (int) (turnEvery * places.size() / 20) + "s.");
    }

    private void tick() {
        var gm = plugin.getGameManagerV2();
        if (gm == null || !gm.isPlaying() || gm.onCycles()) return;                    // round break or paused: nothing appears, no time passes
        clock += STEP;
        var cfg = plugin.getConfig();
        int warn = Math.max(0, cfg.getInt("powerup-spawning.warning-seconds", 3)) * 20;
        boolean early = clock < 20L * cfg.getInt("powerup-spawning.strong-after-seconds", 40);
        while (clock >= nextTurn) {
            nextTurn += turnEvery;
            var turn = plan.next(early);
            if (turn == null) break;
            Item there = activeAt.get(turn.place());
            if (there != null && there.isValid()) continue;           // still occupied: this turn is skipped
            Coming c = new Coming();
            c.place = turn.place(); c.type = turn.type(); c.at = clock + warn;
            coming.add(c);
        }
        double free = cfg.getDouble("powerup-spawning.min-player-distance", 3);
        var locations = plugin.getArenaManager().getPowerupLocations();
        for (var it = coming.iterator(); it.hasNext(); ) {
            Coming c = it.next();
            Location loc = locations.get(c.place);
            if (loc == null || loc.getWorld() == null) { it.remove(); continue; }
            glow(loc, c.type, true);
            if (clock < c.at) continue;
            // Nobody gets it for standing on the spot: wait (at most 10 s) until the place is free.
            if (c.waited < 200 && free > 0 && loc.getNearbyPlayers(free).stream().anyMatch(p -> gm.getPlayersMap().containsKey(p.getUniqueId()) && !nl.kmc.core.Ghosts.isOut(p))) {
                c.waited += STEP;
                continue;
            }
            it.remove();
            spawnAt(loc, c.place, c.type);
        }
        if (clock % 10 == 0) activeAt.forEach((place, item) -> {
            PowerupType type = item.isValid() ? getPowerupType(plugin, item) : null;
            if (type != null) glow(item.getLocation(), type, false);
        });
    }

    /** A ring in the colour of the rarity; a column of light while it is still coming. */
    private void glow(Location at, PowerupType type, boolean soon) {
        var dust = new Particle.DustOptions(color(rarity(type)), soon ? 1.6f : 1.1f);
        for (int i = 0; i < 8; i++) {
            double a = Math.PI * i / 4 + clock * 0.05;
            at.getWorld().spawnParticle(Particle.DUST, at.getX() + Math.cos(a) * 0.7, at.getY() + 0.15, at.getZ() + Math.sin(a) * 0.7, 1, 0, 0, 0, 0, dust);
        }
        if (soon) for (double y = 0.5; y < 6; y += 0.5) at.getWorld().spawnParticle(Particle.DUST, at.getX(), at.getY() + y, at.getZ(), 1, 0.03, 0, 0.03, 0, dust);
    }

    private String rarity(PowerupType type) {
        return plugin.getConfig().getString("powerups." + type.getConfigKey() + ".rarity", "common").toLowerCase(Locale.ROOT);
    }

    private static int value(String rarity) {
        return switch (rarity) { case "legendary" -> 8; case "epic" -> 4; case "rare" -> 2; default -> 1; };
    }

    private static Color color(String rarity) {
        return switch (rarity) { case "legendary" -> Color.ORANGE; case "epic" -> Color.PURPLE; case "rare" -> Color.AQUA; default -> Color.WHITE; };
    }

    public void stop() {
        if (loop != null) { loop.cancel(); loop = null; }
        coming.clear();
        // Remove all active items
        for (Item item : activeAt.values()) {
            if (item != null && !item.isDead()) item.remove();
        }
        activeAt.clear();
        // Anything tagged that is still lying around (a replaced spawn, a reload ...) goes too.
        var tag = new NamespacedKey(plugin, SPAWNER_KEY);
        for (World w : Bukkit.getWorlds())
            for (Item it : w.getEntitiesByClass(Item.class))
                if (it.getPersistentDataContainer().has(tag, PersistentDataType.STRING)) it.remove();
    }

    private void spawnAt(Location loc, String locationKey, PowerupType type) {
        World world = loc.getWorld();
        if (world == null) return;

        int uses = plugin.getConfig().getInt("powerups." + type.getConfigKey() + ".uses", 1);
        ItemStack stack = WeaponFactory.buildPowerup(plugin, type, uses);

        Item item = world.dropItem(loc.clone().add(0, 0.5, 0), stack);
        item.setVelocity(new org.bukkit.util.Vector(0, 0.05, 0));
        item.setUnlimitedLifetime(true); // we control despawn
        item.setPickupDelay(10);
        item.setGlowing(true);
        item.customName(net.kyori.adventure.text.Component.text(
                ChatColor.translateAlternateColorCodes('&',
                        plugin.getConfig().getString("powerups." + type.getConfigKey() + ".display-name", type.name()))));
        item.setCustomNameVisible(true);

        // Tag so the pickup listener knows it's a powerup
        var key = new NamespacedKey(plugin, SPAWNER_KEY);
        item.getPersistentDataContainer().set(key, PersistentDataType.STRING, type.name());

        activeAt.put(locationKey, item);

        world.playSound(loc, Sound.BLOCK_BEACON_ACTIVATE, 0.5f, 1.5f);
        world.spawnParticle(Particle.DUST,
                loc.clone().add(0, 1, 0), 30, 0.5, 0.5, 0.5,
                new Particle.DustOptions(color(rarity(type)), 1.5f));

        announceRarity(type, locationKey);

        // Schedule despawn
        int despawnSec = plugin.getConfig().getInt("powerup-spawning.despawn-seconds", 60);
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (item.isDead() || !item.isValid()) {
                activeAt.remove(locationKey);
                return;
            }
            Item current = activeAt.get(locationKey);
            if (current == item) {
                item.remove();
                activeAt.remove(locationKey);
                world.playSound(loc, Sound.BLOCK_BEACON_DEACTIVATE, 0.3f, 1.5f);
            }
        }, despawnSec * 20L);
    }

    /**
     * Broadcasts an announcement for rare+ powerups so the whole lobby knows
     * something valuable just appeared (and where). Tier comes from
     * {@code powerups.<key>.rarity} (common|rare|epic|legendary).
     */
    private void announceRarity(PowerupType type, String locationKey) {
        String rarity = plugin.getConfig().getString(
                "powerups." + type.getConfigKey() + ".rarity", "common").toLowerCase();
        if (rarity.equals("common")) return;

        // No chat broadcast — just an audio stinger so it isn't spammy.
        // Legendary gets a global stinger; epic/rare a softer ping.
        if (rarity.equals("legendary")) {
            nl.kmc.quake.util.Sfx.playGlobal(plugin, "rarity.legendary",
                    Sound.UI_TOAST_CHALLENGE_COMPLETE, 1f, 1f);
        } else {
            nl.kmc.quake.util.Sfx.playGlobal(plugin, "rarity." + rarity,
                    Sound.BLOCK_NOTE_BLOCK_BELL, 0.7f, 1.4f);
        }
    }

    /** Called by the listener when a powerup item is picked up. */
    public void onPickedUp(Item item) {
        // Remove from tracking
        activeAt.entrySet().removeIf(e -> e.getValue().equals(item));
    }

    public static PowerupType getPowerupType(QuakeCraftPlugin plugin, Item item) {
        if (item == null) return null;
        var key = new NamespacedKey(plugin, SPAWNER_KEY);
        var pdc = item.getPersistentDataContainer();
        if (!pdc.has(key, PersistentDataType.STRING)) return null;
        try {
            return PowerupType.valueOf(pdc.get(key, PersistentDataType.STRING));
        } catch (Exception e) { return null; }
    }
}
