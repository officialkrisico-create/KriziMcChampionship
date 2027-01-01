package nl.kmc.formula.managers;

import nl.kmc.formula.FormulaMCPlugin;
import nl.kmc.formula.boat.Gears;
import nl.kmc.formula.models.Racer;
import nl.kmc.formula.models.Route;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.World;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.entity.Player;
import org.bukkit.inventory.EquipmentSlotGroup;
import org.bukkit.inventory.ItemStack;
import org.bukkit.util.Vector;

import java.util.*;

/** What a driver sees, hears and feels of his own speed: a wider view, lines of wind, the engine, sparks in a drift, spray, leaves and a track that shakes at the edge. */
final class DriveFx {

    private static final int STEP = 2;
    private static final class Dials { int gear = 1, level = -1, last = -1; float exp; double view = -1; long flame; int skid; int had; float hadExp; }

    private final FormulaMCPlugin plugin;
    private final NamespacedKey key;
    private final Map<UUID, Dials> dials = new HashMap<>();
    private final Random rnd = new Random();
    private int clock;

    DriveFx(FormulaMCPlugin plugin) { this.plugin = plugin; key = new NamespacedKey(plugin, "fmc_view"); }

    private boolean on(String name) { return plugin.getConfig().getBoolean("show." + name, true); }

    void tick() { clock += STEP; }

    /** Every second tick for everybody who drives. */
    void drive(Racer r, Player p, Location at, Route route, boolean wet, boolean indoor) {
        Dials d = dials.computeIfAbsent(r.getUuid(), k -> { Dials n = new Dials(); n.had = p.getLevel(); n.hadExp = p.getExp(); return n; });
        Vector v = r.getMotion().velocity();
        double speed = Math.hypot(v.getX(), v.getZ());
        World w = at.getWorld();
        double ux = speed < 1e-3 ? 0 : v.getX() / speed, uz = speed < 1e-3 ? 0 : v.getZ() / speed;
        Location tail = at.clone().add(-ux * 1.3, 0.25, -uz * 1.3);
        int turn = clock + r.getUuid().hashCode() % 8 * STEP;                        // not everybody in the same tick

        if (on("wide-view")) view(p, d, Math.min(0.55, Math.round(Math.max(0, speed - 0.35) * 4) / 4.0 * 0.28));
        if (on("streaks") && speed > 1.0) for (int i = 0; i < (speed > 2 ? 3 : 1); i++) {
            double side = (rnd.nextBoolean() ? 1 : -1) * (2.2 + rnd.nextDouble() * 3), up = 0.6 + rnd.nextDouble() * 3, ahead = 14 + speed * 4;
            Location from = at.clone().add(ux * ahead - uz * side, up, uz * ahead + ux * side);
            p.spawnParticle(Particle.TRAIL, from, 1, 0, 0, 0, 0, new Particle.Trail(from.clone().add(-ux * (ahead + 4), 0, -uz * (ahead + 4)), Color.WHITE, 7));
        }
        engine(p, d, speed);

        boolean ground = !at.clone().subtract(0, 0.4, 0).getBlock().isPassable();
        double slip = Gears.slip(at.getYaw(), v.getX(), v.getZ());
        if (on("drift") && ground && speed > 0.4 && slip > 16 && slip < 150) {
            d.skid += STEP;
            w.spawnParticle(Particle.ELECTRIC_SPARK, tail, 3, 0.45, 0.05, 0.45, 0.25);
            if (d.skid % 4 == 0) w.spawnParticle(Particle.CAMPFIRE_COSY_SMOKE, tail, 1, 0.4, 0.05, 0.4, 0.012);
            if (d.skid > 12 && d.skid % 4 == 0) w.spawnParticle(Particle.LAVA, tail, 1, 0.3, 0, 0.3, 0);
            if (d.skid % 6 == 0) p.playSound(at, Sound.BLOCK_GRINDSTONE_USE, SoundCategory.PLAYERS, 0.16f, 1.7f);
        } else d.skid = 0;

        if (wet && on("splashes") && speed > 0.3) {
            w.spawnParticle(Particle.SPLASH, tail, 5 + (int) (speed * 5), 0.5, 0.15, 0.5, 0.2);
            if (speed > 0.9) w.spawnParticle(Particle.CLOUD, tail, 1, 0.35, 0.1, 0.35, 0.03);
        } else if (on("leaves") && speed > 0.7 && turn % 6 == 0) {
            if (indoor) w.spawnParticle(Particle.ITEM, tail, 2, 0.6, 0.2, 0.6, 0.12, new ItemStack(Material.PAPER));
            else if (rnd.nextInt(3) == 0) w.spawnParticle(Particle.TINTED_LEAVES, tail.clone().add(0, 0.6, 0), 3, 0.7, 0.4, 0.7, 0.1, rnd.nextBoolean() ? Color.fromRGB(0x8FA64B) : Color.fromRGB(0xC98A35));
            else w.spawnParticle(Particle.BLOCK, tail, 4, 0.6, 0.1, 0.6, 0.1, Material.SAND.createBlockData());
        }
        if (on("glow")) w.spawnParticle(Particle.DUST, tail.clone().subtract(0, 0.15, 0), 2, 0.3, 0, 0.3, 0, new Particle.DustOptions(r.getColor(), 1.1f));
        if (d.flame > clock) for (int k = -1; k <= 1; k += 2) {                       // two exhausts
            Location pipe = tail.clone().add(-uz * 0.35 * k, 0.15, ux * 0.35 * k);
            w.spawnParticle(Particle.FLAME, pipe, 0, -ux, 0.08, -uz, 0.32);
            w.spawnParticle(Particle.SOUL_FIRE_FLAME, pipe, 0, -ux, 0.02, -uz, 0.2);
            w.spawnParticle(Particle.FLAME, pipe, 0, -ux, 0.02, -uz, 0.5);
        }
        if (route != null && on("rumble") && speed > 0.45 && turn % 8 == 0) {
            d.last = d.last < 0 ? route.find(at.getX(), at.getZ()) : route.follow(d.last, at.getX(), at.getZ());
            double side = route.beside(d.last, at.getX(), at.getZ());
            if (Math.abs(side) > 4.3) {
                p.sendHurtAnimation(side > 0 ? 90 : 270);
                p.playSound(at, Sound.ENTITY_IRON_GOLEM_STEP, SoundCategory.PLAYERS, 0.7f, 0.6f);
                w.spawnParticle(Particle.BLOCK, tail, 6, 0.4, 0.05, 0.4, 0.1, (clock / 8 % 2 == 0 ? Material.RED_CONCRETE : Material.WHITE_CONCRETE).createBlockData());
            }
        }
    }

    /** The view opens up with the speed; the client does that itself when it thinks you walk fast. */
    private void view(Player p, Dials d, double much) {
        if (Math.abs(d.view - much) < 0.01) return;
        d.view = much;
        var a = p.getAttribute(Attribute.MOVEMENT_SPEED);
        if (a == null) return;
        a.removeModifier(key);
        if (much > 0) a.addTransientModifier(new AttributeModifier(key, much, AttributeModifier.Operation.ADD_SCALAR, EquipmentSlotGroup.ANY));
    }

    /** The experience bar is the rev counter and its number the speed; the engine climbs through its gears. */
    private void engine(Player p, Dials d, double speed) {
        int gear = Gears.gear(speed, d.gear), kmh = Gears.kmh(speed);
        float revs = Math.round(Gears.revs(speed, gear) * 20) / 20f * 0.99f;
        if (on("dials")) {
            if (kmh != d.level && (clock % 4 == 0 || kmh == 0)) p.setLevel(d.level = kmh);
            if (revs != d.exp) p.setExp(d.exp = revs);
        }
        if (on("engine")) {
            if (gear > d.gear) { p.playSound(p.getLocation(), Sound.BLOCK_PISTON_CONTRACT, SoundCategory.PLAYERS, 0.25f, 1.8f); if (gear > 3) p.playSound(p.getLocation(), Sound.ENTITY_BLAZE_SHOOT, SoundCategory.PLAYERS, 0.08f, 1.9f); }
            else if (gear < d.gear) p.playSound(p.getLocation(), Sound.ENTITY_GENERIC_EXTINGUISH_FIRE, SoundCategory.PLAYERS, 0.08f, 1.6f);
            if (clock % 4 == 0) p.playSound(p.getLocation(), Sound.BLOCK_NOTE_BLOCK_DIDGERIDOO, SoundCategory.PLAYERS, speed < 0.05 ? 0.12f : 0.22f, Gears.pitch(speed, gear));
        }
        d.gear = gear;
    }

    /** A flame out of the exhaust for a second: he has just driven past somebody. */
    void flame(UUID id) {
        Dials d = dials.get(id);
        Player p = Bukkit.getPlayer(id);
        if (d == null || p == null || !on("exhaust")) return;
        d.flame = clock + 22;
        p.getWorld().playSound(p.getLocation(), Sound.ITEM_FIRECHARGE_USE, SoundCategory.PLAYERS, 0.7f, 1.4f);
    }

    /** He does not drive any more: his view and his bar as they were. */
    void stop(UUID id) {
        Dials d = dials.remove(id);
        Player p = Bukkit.getPlayer(id);
        if (d == null || p == null) return;
        var a = p.getAttribute(Attribute.MOVEMENT_SPEED);
        if (a != null) a.removeModifier(key);
        p.setLevel(d.had);
        p.setExp(d.hadExp);
    }

    void clear() { List.copyOf(dials.keySet()).forEach(this::stop); }
}
