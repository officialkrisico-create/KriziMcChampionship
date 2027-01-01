package nl.kmc.kmccore.lobby.living;

import nl.kmc.kmccore.fx.Boxes;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.entity.BlockDisplay;
import org.joml.Quaternionf;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** What is left of Chaos Carousel: for a minute loose blocks float through the lobby, and then they drop. */
final class Drift {

    static final int TICKS = 1200, STEP = 20, BLOCKS = 40;
    private static final Material[] OF = {Material.PINK_CONCRETE, Material.PURPLE_CONCRETE, Material.YELLOW_CONCRETE, Material.LIGHT_BLUE_CONCRETE, Material.LIME_CONCRETE,
            Material.SLIME_BLOCK, Material.JUKEBOX, Material.TNT, Material.CRAFTING_TABLE, Material.GRASS_BLOCK};

    private final Location middle;
    private final List<BlockDisplay> blocks = new ArrayList<>();
    private final double[][] how = new double[BLOCKS][];
    private int age;

    Drift(Location middle) {
        this.middle = middle;
        Random rnd = new Random();
        for (int i = 0; i < BLOCKS; i++) {
            how[i] = new double[]{rnd.nextDouble() * Math.PI * 2, 5 + rnd.nextDouble() * 24, 2.5 + rnd.nextDouble() * 8, 0.5 + rnd.nextDouble() * 1.1, (rnd.nextDouble() - 0.5) * 0.5, rnd.nextDouble() * 6};
            BlockDisplay d = Boxes.block(middle, OF[i % OF.length]);
            d.addScoreboardTag(Figure.TAG);
            blocks.add(d);
        }
    }

    boolean tick(int step) {
        age += step;
        if (age > TICKS + 24 || !blocks.get(0).isValid()) return false;
        boolean fall = age >= TICKS;
        if (age % STEP >= step && !(fall && age < TICKS + step)) return true;
        for (int i = 0; i < BLOCKS; i++) {
            double[] h = how[i];
            double a = h[0] + age * 0.0012 * (i % 2 == 0 ? 1 : -1), up = fall ? h[3] / 2 : h[2] * Math.min(1, age / 60.0) + Math.sin(age * 0.04 + h[5]) * 0.9;
            Boxes.put(blocks.get(i), Math.cos(a) * h[1], up, Math.sin(a) * h[1],
                    new Quaternionf().rotateXYZ((float) (age * 0.05 * h[4]), (float) (age * 0.03 * h[4] + h[5]), fall ? 0 : (float) (age * 0.02 * h[4])), h[3], h[3], h[3], fall ? 10 : STEP);
        }
        if (fall && age < TICKS + step) middle.getWorld().playSound(middle, org.bukkit.Sound.BLOCK_STONE_FALL, 2f, 0.7f);
        if (!fall) middle.getWorld().spawnParticle(Particle.PORTAL, middle.clone().add(0, 4, 0), 20, 14, 3, 14, 0.2);
        return true;
    }

    int size() { return blocks.size(); }

    void remove() { blocks.forEach(BlockDisplay::remove); }
}
