package nl.kmc.kmccore.style;

import nl.kmc.core.domain.KMCTeam;
import nl.kmc.kmccore.fx.Boxes;
import nl.kmc.kmccore.fx.FxMath;
import nl.kmc.kmccore.lobby.living.Figure;
import org.bukkit.*;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.function.Supplier;

/** The logo of a team as one firework: a spark goes up, bursts into 35 lights that fly to their places, twinkles there and rains down. */
public final class LogoFirework {

    private static final int STEP = 2, UP = 16, SPREAD = 10, FALL = 26;

    private final JavaPlugin plugin;
    private final Supplier<Location> where;
    private final Logo logo;
    private final Color team;
    private final Material cloth;
    private final double cell;
    private final int stay;
    private final Random rnd = new Random();
    private final List<BlockDisplay> lights = new ArrayList<>();
    private final BukkitTask task;
    private Location at;
    private int age;

    /**
     * @param where the middle of the picture; it looks the way this place looks, and may move
     * @param cell  the size of one block of it
     * @param stay  how many ticks the picture hangs there
     */
    public LogoFirework(JavaPlugin plugin, Supplier<Location> where, KMCTeam team, Logo logo, double cell, int stay) {
        this.plugin = plugin;
        this.where = where;
        this.logo = logo;
        this.team = nl.kmc.kmccore.util.TeamArmor.chatColorToColor(team.getColor());
        this.cloth = Boxes.concrete(team.getColor());
        this.cell = cell;
        this.stay = stay;
        this.at = where.get();
        task = Bukkit.getScheduler().runTaskTimer(plugin, this::tick, 1, STEP);
    }

    private void tick() {
        Location now = where.get();
        if (now == null || now.getWorld() != at.getWorld()) { stop(); return; }
        World w = at.getWorld();
        if (age < UP) {
            double far = (1 - age / (double) UP) * cell * 11;
            Location l = now.clone().subtract(0, far, 0);
            w.spawnParticle(Particle.FIREWORK, l, 4, 0.05, 0.2, 0.05, 0.02);
            if (age == 0) w.playSound(now, Sound.ENTITY_FIREWORK_ROCKET_LAUNCH, 3f, 0.8f);
        } else if (age == UP) {
            at = now.clone();
            for (int i = 0; i < Logo.WIDE * Logo.TALL; i++) {
                BlockDisplay d = Boxes.block(at, logo.block(i % Logo.WIDE, i / Logo.WIDE, cloth));
                d.addScoreboardTag(Figure.TAG);
                d.setViewRange(6);
                lights.add(d);
            }
            w.playSound(now, Sound.ENTITY_FIREWORK_ROCKET_LARGE_BLAST, 4f, 0.7f);
            w.playSound(now, Sound.ENTITY_FIREWORK_ROCKET_TWINKLE, 4f, 1f);
            w.spawnParticle(Particle.FLASH, at, 1, 0, 0, 0, 0, Color.WHITE);
        } else {
            int t = age - UP, gone = t - SPREAD - stay;
            if (gone > FALL) { stop(); return; }
            Quaternionf q = new Quaternionf().rotateY((float) Math.toRadians(-now.getYaw()));
            Vector3f moved = now.toVector().subtract(at.toVector()).toVector3f();
            for (int i = 0; i < lights.size(); i++) {
                int x = i % Logo.WIDE, y = i / Logo.WIDE;
                double open = FxMath.easeOut(Math.min(1, t / (double) SPREAD)), size = cell * 0.8 * open;
                double sway = gone > 0 ? 0 : Math.sin(age * 0.11 + x * 0.7) * cell * 0.25, down = gone > 0 ? gone * gone * 0.012 * cell * (1 + (i * 7 % 5) * 0.25) : 0;
                if (gone > 0) size *= Math.max(0.01, 1 - gone / (double) FALL);
                Vector3f v = q.transform(new Vector3f((float) ((x - Logo.WIDE / 2) * cell * open), (float) ((Logo.TALL / 2 - y) * cell * open - down), (float) sway)).add(moved);
                Quaternionf turn = new Quaternionf(q).rotateX((float) ((1 - open) * 4 + (gone > 0 ? gone * 0.2 : 0)));
                Boxes.put(lights.get(i), v.x, v.y, v.z, turn, size, size, size, STEP);
                if (rnd.nextInt(gone > 0 ? 6 : 12) == 0) w.spawnParticle(Particle.DUST, at.getX() + v.x, at.getY() + v.y, at.getZ() + v.z, 2, cell * 0.3, cell * 0.3, cell * 0.3, 0,
                        new Particle.DustOptions(logo.light(x, y, team), 1.6f));
            }
            if (gone <= 0 && t % 14 == 0) w.playSound(now, Sound.ENTITY_FIREWORK_ROCKET_TWINKLE_FAR, 2f, 1.3f);
        }
        age += STEP;
    }

    public boolean over() { return task.isCancelled(); }

    public void stop() { task.cancel(); lights.forEach(BlockDisplay::remove); lights.clear(); }
}
