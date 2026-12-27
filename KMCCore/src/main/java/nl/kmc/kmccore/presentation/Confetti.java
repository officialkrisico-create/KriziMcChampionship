package nl.kmc.kmccore.presentation;

import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.World;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;

import java.util.Random;

/**
 * Coloured confetti for a winner: a shower of dust particles that falls around a spot. The bigger the win (the points between first and
 * second place), the more there is. Only particles, so it is harmless and needs no resource pack.
 */
public final class Confetti {

    private Confetti() { }

    private static final Color[] COLOURS = {
            Color.fromRGB(0xFFD700), Color.fromRGB(0xFF4D4D), Color.fromRGB(0x4DA6FF), Color.fromRGB(0x57E389),
            Color.fromRGB(0xFF8AE2), Color.fromRGB(0xFFFFFF), Color.fromRGB(0xFFA24D)};

    /** How big the show is, 1 (a close finish) to 3 (a runaway win), from the points between the winner and the runner-up. */
    public static int intensity(int topPoints, int secondPoints) {
        int gap = Math.max(0, topPoints - Math.max(0, secondPoints));
        if (topPoints <= 0) return 1;
        double rel = gap / (double) topPoints;
        return rel < 0.10 ? 1 : rel < 0.35 ? 2 : 3;
    }

    /** Particles per tick for an intensity. */
    public static int perTick(int intensity) { return switch (Math.max(1, Math.min(3, intensity))) { case 1 -> 6; case 2 -> 12; default -> 22; }; }

    /** One burst of confetti around {@code at}. */
    public static void burst(Location at, int intensity, Random rnd) {
        World w = at.getWorld();
        if (w == null) return;
        int n = perTick(intensity);
        for (int i = 0; i < n; i++) {
            double x = at.getX() + (rnd.nextDouble() - 0.5) * 7, z = at.getZ() + (rnd.nextDouble() - 0.5) * 7, y = at.getY() + 3.5 + rnd.nextDouble() * 2.5;
            Color c = COLOURS[rnd.nextInt(COLOURS.length)];
            w.spawnParticle(Particle.DUST, x, y, z, 1, 0.05, -0.2, 0.05, 0, new Particle.DustOptions(c, 1.3f));
        }
        if (intensity >= 2) w.spawnParticle(Particle.FIREWORK, at.clone().add(0, 2.5, 0), 6 * intensity, 0.8, 0.6, 0.8, 0.08);
    }

    /** Confetti that keeps falling for {@code ticks} ticks around a spot that may move (the supplier is asked every tick). */
    public static BukkitTask shower(JavaPlugin plugin, java.util.function.Supplier<Location> where, int intensity, int ticks) {
        Random rnd = new Random();
        int[] left = {ticks};
        BukkitTask[] self = new BukkitTask[1];
        self[0] = plugin.getServer().getScheduler().runTaskTimer(plugin, () -> {
            Location l = where.get();
            if (l == null || left[0]-- <= 0) { self[0].cancel(); return; }
            burst(l, intensity, rnd);
        }, 1L, 1L);
        return self[0];
    }
}
