package nl.kmc.skybound;

import nl.kmc.kmccore.fx.Boxes;
import nl.kmc.kmccore.fx.Effects;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.block.Block;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;
import org.joml.Quaternionf;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.function.BooleanSupplier;

/** Mud that bubbles, splashes and drips off people, confetti at the checkpoints, and foam over the course. */
final class SprintShow {

    private static final int BUBBLES = 24, SPOTS = 150, FLAKES = 110;
    private static final List<Material> MUD = List.of(Material.MUD, Material.PACKED_MUD, Material.MUD, Material.BROWN_CONCRETE_POWDER);
    private static final List<Material> PARTY = List.of(Material.RED_CONCRETE, Material.YELLOW_CONCRETE, Material.LIME_CONCRETE, Material.LIGHT_BLUE_CONCRETE, Material.MAGENTA_CONCRETE, Material.ORANGE_CONCRETE);

    /** Something that swells, stays and shrinks. */
    private static final class Lump {
        final BlockDisplay d; final double size, flat; final int grow, stay, shrink; final boolean pop; int age;
        Lump(BlockDisplay d, double size, double flat, int grow, int stay, int shrink, boolean pop) { this.d = d; this.size = size; this.flat = flat; this.grow = grow; this.stay = stay; this.shrink = shrink; this.pop = pop; }
    }

    private final Effects fx;
    private final Random rnd = new Random();
    private final List<Lump> bubbles = new ArrayList<>(), spots = new ArrayList<>(), foam = new ArrayList<>();
    private final Map<Integer, Long> shotAt = new HashMap<>();

    SprintShow(JavaPlugin plugin, BooleanSupplier paused) { fx = new Effects(plugin, paused); }

    void clear() {
        fx.clear();
        for (List<Lump> l : List.of(bubbles, spots, foam)) { l.forEach(b -> b.d.remove()); l.clear(); }
    }

    int parts() { return fx.parts() + bubbles.size() + spots.size() + foam.size(); }

    /** Every step: what lies there grows and shrinks. */
    void tick(int step) { for (List<Lump> l : List.of(bubbles, spots, foam)) age(l, step); }

    private void age(List<Lump> list, int step) {
        for (Iterator<Lump> it = list.iterator(); it.hasNext(); ) {
            Lump b = it.next();
            int was = b.age;
            b.age += step;
            if (was == 0) grow(b, b.size, b.grow);
            else if (was < b.grow + b.stay && b.age >= b.grow + b.stay) {
                if (b.pop) {
                    Location l = b.d.getLocation().add(0, b.size * b.flat / 2, 0);
                    l.getWorld().spawnParticle(Particle.BLOCK, l, 8, 0.2, 0.1, 0.2, 0, Material.MUD.createBlockData());
                    l.getWorld().playSound(l, Sound.BLOCK_BUBBLE_COLUMN_BUBBLE_POP, 0.5f, 0.5f + rnd.nextFloat() * 0.3f);
                }
                grow(b, 0.01, b.shrink);
            } else if (b.age > b.grow + b.stay + b.shrink) { b.d.remove(); it.remove(); }
        }
    }

    private static void grow(Lump b, double size, int ticks) { Boxes.put(b.d, 0, size * b.flat / 2, 0, new Quaternionf().rotateY(b.d.getEntityId() * 0.7f), size, size * b.flat, size, ticks); }

    private static boolean mud(Block b) { return b.getType() == Material.MUD || b.getType() == Material.PACKED_MUD; }

    /** A bubble somewhere in the mud near this player. */
    void bubble(Player p, double level) {
        if (bubbles.size() >= BUBBLES) return;
        Location l = p.getLocation().add(rnd.nextInt(33) - 16, 0, rnd.nextInt(33) - 16);
        l.setY(Math.floor(level) - 1);
        if (!l.isChunkLoaded()) return;
        for (int i = 0; i < 4; i++, l.add(0, -1, 0)) {
            Block b = l.getBlock();
            if (!mud(b) || !b.getRelative(0, 1, 0).isEmpty()) continue;
            Location at = b.getLocation().add(0.5, 1, 0.5);
            bubbles.add(new Lump(Boxes.block(at, rnd.nextInt(3) == 0 ? Material.PACKED_MUD : Material.MUD), 0.5 + rnd.nextDouble() * 0.9, 0.7, 24 + rnd.nextInt(20), 4, 3, true));
            return;
        }
    }

    /** Somebody lands in the mud. */
    void splash(Location at) {
        Location l = at.clone();
        for (int i = 0; i < 4 && l.getBlock().isPassable(); i++) l.add(0, -1, 0);
        boolean wet = l.getBlock().isLiquid() || at.getBlock().isLiquid();
        l.setY(Math.floor(l.getY()) + 1);
        if (wet) {
            at.getWorld().spawnParticle(Particle.SPLASH, at, 60, 0.6, 0.3, 0.6, 0.2);
            at.getWorld().playSound(at, Sound.ENTITY_PLAYER_SPLASH_HIGH_SPEED, 1f, 1f);
        } else if (mud(l.clone().add(0, -1, 0).getBlock())) {
            fx.chunks(l, MUD, 12, 1.7, 0.42);
            fx.shockwave(l, 2.6, 12, Material.MUD);
            l.getWorld().spawnParticle(Particle.BLOCK, l, 50, 0.6, 0.3, 0.6, 0, Material.MUD.createBlockData());
            l.getWorld().playSound(l, Sound.BLOCK_MUD_FALL, 1.6f, 0.6f);
            l.getWorld().playSound(l, Sound.ENTITY_SLIME_SQUISH, 1f, 0.6f);
        }
    }

    /** A muddy footprint on the floor, and drops off his clothes. */
    void trail(Player p) {
        Location l = p.getLocation();
        p.getWorld().spawnParticle(Particle.FALLING_DUST, l.clone().add(0, 0.9, 0), 3, 0.25, 0.4, 0.25, 0, Material.MUD.createBlockData());
        if (!p.isOnGround() || spots.size() >= SPOTS) return;
        l.setY(Math.floor(l.getY() + 0.01) + 0.005 + rnd.nextDouble() * 0.01);
        spots.add(new Lump(Boxes.block(l.add(rnd.nextDouble() * 0.4 - 0.2, 0, rnd.nextDouble() * 0.4 - 0.2), Material.MUD), 0.35 + rnd.nextDouble() * 0.35, 0.05, 2, 140, 20, false));
        if (rnd.nextInt(3) == 0) p.getWorld().playSound(l, Sound.BLOCK_MUD_STEP, 0.6f, 0.8f);
    }

    /** The two tubes of a checkpoint fire; not more than twice a second, however many people arrive. */
    void confetti(int index, Location[] tubes, long tick) {
        if (shotAt.getOrDefault(index, -100L) + 10 > tick) return;
        shotAt.put(index, tick);
        for (Location t : tubes) {
            fx.chunks(t, PARTY, 10, 2.0, 0.17);
            for (Color c : new Color[]{Color.RED, Color.YELLOW, Color.LIME, Color.AQUA, Color.FUCHSIA})
                t.getWorld().spawnParticle(Particle.DUST, t.clone().add(0, 1.6, 0), 9, 0.9, 1.1, 0.9, 0, new Particle.DustOptions(c, 1.3f));
            t.getWorld().playSound(t, Sound.ENTITY_FIREWORK_ROCKET_BLAST, 1f, 1.5f);
        }
    }

    /** Lumps of foam around somebody. */
    void foam(Player p) {
        for (int i = 0; i < 2 && foam.size() < FLAKES; i++) {
            Location l = p.getLocation().add(p.getVelocity().setY(0).multiply(6)).add(rnd.nextDouble() * 6 - 3, 0, rnd.nextDouble() * 6 - 3);
            l.setY(Math.floor(l.getY()) + 0.5);
            for (int k = 0; k < 4 && l.getBlock().isPassable(); k++) l.add(0, -1, 0);
            if (l.getBlock().isPassable() || mud(l.getBlock())) continue;
            l.setY(Math.floor(l.getY()) + 0.98);
            foam.add(new Lump(Boxes.block(l, rnd.nextInt(5) == 0 ? Material.WHITE_STAINED_GLASS : Material.SNOW_BLOCK), 0.5 + rnd.nextDouble() * 1.1, 0.55 + rnd.nextDouble() * 0.3, 10, 50 + rnd.nextInt(40), 14, false));
        }
        p.getWorld().spawnParticle(Particle.SNOWFLAKE, p.getLocation().add(0, 3, 0), 10, 2.5, 1, 2.5, 0.02);
    }

    void door(Location at, Material m) {
        fx.chunks(at, List.of(m, Material.WHITE_CONCRETE), 8, 1.2, 0.3);
        at.getWorld().playSound(at, Sound.ENTITY_ZOMBIE_BREAK_WOODEN_DOOR, 0.7f, 1.3f);
    }
}
