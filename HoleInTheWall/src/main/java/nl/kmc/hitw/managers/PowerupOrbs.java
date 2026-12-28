package nl.kmc.hitw.managers;

import nl.kmc.hitw.models.Arena;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.entity.Display;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Random;

/**
 * Glowing orbs that appear on the platform between the walls; whoever touches one gets a short boost: speed, a higher jump or slow-motion
 * walls for everybody. Off with {@code orbs.enabled: false}; see {@code orbs.*} in config.yml.
 */
public final class PowerupOrbs {

    /** What an orb gives. */
    public enum Kind {
        SPEED, LEAP, SLOWMO;

        public static Kind parse(String s) {
            if (s == null) return null;
            try { return valueOf(s.trim().toUpperCase(Locale.ROOT)); } catch (IllegalArgumentException e) { return null; }
        }

        /** A random one of the enabled kinds (names that are not a kind are ignored); null when none is left. */
        public static Kind pick(List<String> enabled, Random rnd) {
            List<Kind> pool = new ArrayList<>();
            if (enabled != null) for (String s : enabled) { Kind k = parse(s); if (k != null && !pool.contains(k)) pool.add(k); }
            return pool.isEmpty() ? null : pool.get(rnd.nextInt(pool.size()));
        }
    }

    private record Orb(ItemDisplay display, Location at, long expiresTick, Kind kind) {}

    private final JavaPlugin plugin;
    private final Arena arena;
    private final List<Orb> orbs = new ArrayList<>();
    private long nextSpawnTick = Long.MAX_VALUE;
    private long slowUntilTick = -1;

    public PowerupOrbs(JavaPlugin plugin, Arena arena) {
        this.plugin = plugin;
        this.arena = arena;
    }

    /** A new round: forget everything and plan the first orb. */
    public void reset() {
        clear();
        nextSpawnTick = Math.round(plugin.getConfig().getDouble("orbs.first-after-seconds", 8) * 20);
    }

    public void clear() {
        for (Orb o : orbs) if (o.display().isValid()) o.display().remove();
        orbs.clear();
        slowUntilTick = -1;
        nextSpawnTick = Long.MAX_VALUE;
    }

    /** Factor on the speed of the walls: below 1 while a slow-motion orb is active. */
    public double wallSpeedFactor(long tick) {
        return tick < slowUntilTick ? plugin.getConfig().getDouble("orbs.slowmo.factor", 0.55) : 1.0;
    }

    /** Once per game tick: spawns orbs, lets them expire, and gives them to the player who touches one. */
    public void tick(long tick, List<Player> alive, Random rnd) {
        var cfg = plugin.getConfig();
        if (!cfg.getBoolean("orbs.enabled", true) || arena.getWorld() == null) return;

        for (var it = orbs.iterator(); it.hasNext(); ) {
            Orb o = it.next();
            if (tick >= o.expiresTick() || !o.display().isValid()) { if (o.display().isValid()) o.display().remove(); it.remove(); continue; }
            if (tick % 8 == 0) arena.getWorld().spawnParticle(Particle.END_ROD, o.at().clone().add(0, 0.3, 0), 2, 0.2, 0.3, 0.2, 0.01);
            for (Player p : alive) {
                Location l = p.getLocation();
                if (Math.abs(l.getY() - o.at().getY()) > 2.5) continue;
                double dx = l.getX() - o.at().getX(), dz = l.getZ() - o.at().getZ();
                if (dx * dx + dz * dz > 1.5 * 1.5) continue;
                give(p, o.kind(), tick);
                o.display().remove();
                it.remove();
                break;
            }
        }

        if (tick >= nextSpawnTick) {
            nextSpawnTick = tick + Math.round(Math.max(3, cfg.getDouble("orbs.interval-seconds", 14)) * 20);
            if (orbs.size() < cfg.getInt("orbs.max-at-once", 2)) spawn(tick, rnd);
        }
    }

    private void spawn(long tick, Random rnd) {
        Kind kind = Kind.pick(plugin.getConfig().getStringList("orbs.effects"), rnd);
        if (kind == null) return;
        World w = arena.getWorld();
        double a = rnd.nextDouble() * Math.PI * 2, r = Math.sqrt(rnd.nextDouble()) * arena.getLiveRadius() * 0.7;
        Location at = new Location(w, arena.centerX() + Math.cos(a) * r, arena.floorY() + 1.0, arena.centerZ() + Math.sin(a) * r);
        Material icon = switch (kind) { case SPEED -> Material.SUGAR; case LEAP -> Material.RABBIT_FOOT; case SLOWMO -> Material.CLOCK; };
        ItemDisplay d = w.spawn(at, ItemDisplay.class, e -> {
            e.setItemStack(new ItemStack(icon));
            e.setBillboard(Display.Billboard.CENTER);
            e.setGlowing(true);
            e.setPersistent(false);
            e.setBrightness(new Display.Brightness(15, 15));
            e.setTransformation(new org.bukkit.util.Transformation(new org.joml.Vector3f(), new org.joml.Quaternionf(),
                    new org.joml.Vector3f(0.9f, 0.9f, 0.9f), new org.joml.Quaternionf()));
        });
        long life = Math.round(plugin.getConfig().getDouble("orbs.lifetime-seconds", 12) * 20);
        orbs.add(new Orb(d, at, tick + life, kind));
        w.playSound(at, Sound.BLOCK_AMETHYST_BLOCK_CHIME, 0.8f, 1.6f);
    }

    private void give(Player p, Kind kind, long tick) {
        var cfg = plugin.getConfig();
        switch (kind) {
            case SPEED -> p.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, 20 * 6, 1, true, true, true));
            case LEAP -> p.addPotionEffect(new PotionEffect(PotionEffectType.JUMP_BOOST, 20 * 8, 0, true, true, true));
            case SLOWMO -> slowUntilTick = tick + Math.round(cfg.getDouble("orbs.slowmo.seconds", 4) * 20);
        }
        p.playSound(p.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 0.8f, 1.5f);
        p.getWorld().spawnParticle(Particle.HAPPY_VILLAGER, p.getLocation().add(0, 1, 0), 12, 0.4, 0.5, 0.4, 0);
        var lm = nl.kmc.kmccore.KMCCore.getInstance().getLanguageManager();
        p.sendActionBar(net.kyori.adventure.text.Component.text(lm.tr(p, "hitw.orb." + kind.name().toLowerCase(Locale.ROOT))));
        if (kind == Kind.SLOWMO)
            for (Player other : p.getWorld().getPlayers()) if (!other.equals(p)) other.sendActionBar(net.kyori.adventure.text.Component.text(lm.tr(other, "hitw.orb.slowmo-other", p.getName())));
    }
}
