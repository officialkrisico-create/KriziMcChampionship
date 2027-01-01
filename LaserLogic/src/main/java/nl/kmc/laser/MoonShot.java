package nl.kmc.laser;

import nl.kmc.kmccore.fx.Boxes;
import nl.kmc.kmccore.fx.Effects;
import org.bukkit.*;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.entity.Player;
import org.bukkit.util.Vector;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.*;

/** The end of the game: everybody points at the moon together, and where they point on average the giant beam goes. Long enough on the moon and it bursts. No points. */
final class MoonShot {

    private static final double R = 5;
    private static final int NEED = 90;
    private final Location tip, middle;
    private final Effects fx;
    private final int until;
    private final List<BlockDisplay> moon = new ArrayList<>();
    private final BlockDisplay core, glass, glow;
    private final Vector aim;
    private int age, charge, burst = -1;

    MoonShot(Location tip, Location middle, Effects fx, int ticks) {
        this.tip = tip; this.middle = middle; this.fx = fx; until = ticks;
        for (int i = 0; i < 18; i++) moon.add(Boxes.block(middle, i / 2 % 3 == 1 ? Material.LIGHT_GRAY_CONCRETE : Material.END_STONE));
        core = Boxes.block(tip, Material.SEA_LANTERN);
        glass = Boxes.block(tip, Material.LIGHT_BLUE_STAINED_GLASS);
        glow = Boxes.block(tip, Material.WHITE_STAINED_GLASS);
        aim = middle.toVector().add(new Vector(0, 2 * R, 0));
    }

    Location moon() { return middle.clone().add(Math.sin(age * 0.022) * 5, Math.cos(age * 0.03) * 1.2, Math.sin(age * 0.014) * 4); }
    double charged() { return burst >= 0 ? 1 : charge / (double) NEED; }
    boolean hit() { return burst >= 0; }
    int left() { return Math.max(0, until - age); }

    /** Every two ticks. @return true when it is over */
    boolean tick(List<Player> players) {
        age += 2;
        if (burst >= 0) { burst += 2; return burst > 80; }
        if (age >= until) return true;
        Location m = moon();
        Vector sum = new Vector();
        int n = 0;
        for (Player p : players) {
            Vector eye = p.getEyeLocation().toVector(), look = p.getEyeLocation().getDirection(), to = m.toVector().subtract(eye);
            Vector at = eye.add(look.multiply(Math.max(5, to.dot(look)))), off = at.clone().subtract(m.toVector());
            if (off.length() > 24) at = m.toVector().add(off.multiply(24 / off.length()));
            sum.add(at);
            n++;
        }
        if (n > 0) aim.add(sum.multiply(1.0 / n).subtract(aim).multiply(0.25));
        Vector way = aim.clone().subtract(tip.toVector());
        if (way.lengthSquared() < 1) way.setY(1);
        way.normalize();
        Vector to = m.toVector().subtract(tip.toVector());
        double along = to.dot(way), wrong = to.clone().subtract(way.clone().multiply(along)).length();
        boolean on = along > 0 && wrong < R;
        charge = Math.max(0, charge + (on ? 2 : -1));
        double far = on ? along - Math.sqrt(R * R - wrong * wrong) : 34, k = Math.min(1, age / 30.0), wide = 0.8 + 1.4 * charged() + 0.15 * Math.sin(age * 0.6);
        Quaternionf q = new Quaternionf().rotationTo(new Vector3f(1, 0, 0), new Vector3f((float) way.getX(), (float) way.getY(), (float) way.getZ()));
        double half = far * k / 2;
        for (int i = 0; i < 3; i++) Boxes.put(i == 0 ? core : i == 1 ? glass : glow, way.getX() * half, way.getY() * half, way.getZ() * half, q, far * k, wide * (i == 0 ? 0.4 : i == 1 ? 0.8 : 1.15), wide * (i == 0 ? 0.4 : i == 1 ? 0.8 : 1.15), 2);
        sphere(m, k * (1 + 0.12 * charged()) + (on ? 0.02 * Math.sin(age * 1.7) : 0));
        World w = m.getWorld();
        if (on && age % 4 == 0) w.spawnParticle(Particle.LAVA, tip.clone().add(way.clone().multiply(far)), 6, 0.6, 0.6, 0.6, 0, null, true);
        if (age % 10 == 0) for (Player p : players) p.playSound(p.getLocation(), Sound.BLOCK_BEACON_AMBIENT, 1f, (float) (0.6 + 1.3 * charged()));
        if (charge >= NEED) burst(m, players);
        return false;
    }

    /** Nine slices, each of two squares on top of each other: round enough. */
    private void sphere(Location m, double size) {
        Location from = moon.getFirst().getLocation();
        for (int i = 0; i < 18; i++) {
            double h = (i / 2 - 4) * R * 2 / 9, r = Math.sqrt(R * R - h * h) * 0.92;
            Boxes.put(moon.get(i), m.getX() - from.getX(), m.getY() - from.getY() + h * size, m.getZ() - from.getZ(), new Quaternionf().rotateY((float) (age * 0.01 + (i & 1) * Math.PI / 4)), r * 2 * size * 0.88, R * 2 / 9 * size + 0.01, r * 2 * size * 0.88, 2);
        }
    }

    private void burst(Location m, List<Player> players) {
        burst = 0;
        moon.forEach(BlockDisplay::remove);
        moon.clear();
        for (BlockDisplay d : List.of(core, glass, glow)) Boxes.hide(d);
        for (int i = 0; i < 4; i++) fx.chunks(m, List.of(Material.END_STONE, Material.LIGHT_GRAY_CONCRETE, Material.GOLD_BLOCK, Material.SEA_LANTERN), 24, 2 + i, 2.6 - i * 0.4);
        for (int i = 0; i < 3; i++) fx.shockwave(m.clone().add(0, i * 1.5 - 1.5, 0), 13 + i * 3, 24 + i * 6, i == 1 ? Material.GOLD_BLOCK : Material.SEA_LANTERN);
        m.getWorld().spawnParticle(Particle.EXPLOSION_EMITTER, m, 8, 3, 3, 3, 0, null, true);
        m.getWorld().spawnParticle(Particle.END_ROD, m, 250, 3, 3, 3, 0.5, null, true);
        for (Player p : players) { p.playSound(p.getLocation(), Sound.ENTITY_GENERIC_EXPLODE, 1f, 0.5f); p.playSound(p.getLocation(), Sound.ENTITY_WITHER_DEATH, 0.5f, 1.6f); p.playSound(p.getLocation(), Sound.UI_TOAST_CHALLENGE_COMPLETE, 1f, 1f); }
    }

    int displays() { return moon.size() + 3; }
    void remove() { moon.forEach(BlockDisplay::remove); moon.clear(); core.remove(); glass.remove(); glow.remove(); }
}
