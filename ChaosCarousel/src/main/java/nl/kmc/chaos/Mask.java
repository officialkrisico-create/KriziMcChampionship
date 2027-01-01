package nl.kmc.chaos;

import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.entity.Display;
import org.joml.Quaternionf;

import java.util.*;

/**
 * The face of the wheel, as big as a house. Its parts turn to whoever looks at them, so everybody sees it looking at himself. It blinks,
 * looks about, talks along with what it says, and gets horns when it is furious.
 */
final class Mask {

    /** colour, slant of the brows, height of the brows, curve of the mouth, how far the mouth is open, size of the pupils, how far the lids are shut */
    enum Mood {
        HAPPY(Material.YELLOW_CONCRETE, -0.15, 0.1, 1, 0.1, 1, 0), SLY(Material.ORANGE_CONCRETE, 0.25, 0, 0.7, 0.05, 0.9, 0.35), CROSS(Material.RED_TERRACOTTA, 0.45, -0.05, -0.5, 0.1, 0.8, 0.15),
        FURIOUS(Material.RED_CONCRETE, 0.7, -0.12, -0.9, 0.5, 0.55, 0), ASLEEP(Material.YELLOW_CONCRETE, 0, 0, 0.2, 0, 1, 1), WAKING(Material.ORANGE_CONCRETE, 0.1, 0.1, 0, 0.05, 0.9, 0.5), STARING(Material.RED_CONCRETE, 0.5, 0, -0.4, 0.05, 0.5, 0);
        final Material skin; final double slant, brow, curve, open, pupil, lid;
        Mood(Material skin, double slant, double brow, double curve, double open, double pupil, double lid) { this.skin = skin; this.slant = slant; this.brow = brow; this.curve = curve; this.open = open; this.pupil = pupil; this.lid = lid; }
    }

    private static final int TICKS = 4;
    private final Stage s;
    private final double u;
    private final List<BlockDisplay> head = new ArrayList<>(), eyes = new ArrayList<>(), pupils = new ArrayList<>(), lids = new ArrayList<>(), brows = new ArrayList<>(), mouth = new ArrayList<>(), horns = new ArrayList<>();
    private final BlockDisplay throat;
    private final Random rnd = new Random();
    private Mood mood = Mood.HAPPY;
    private int t, blink = 30, talk;
    private double lookX, lookY, slant, brow, curve = 1, open, lid, horn;

    Mask(Stage s) {
        this.s = s;
        u = s.disc.radius * 0.17;
        for (int i = 0; i < 3; i++) head.add(part(mood.skin));
        for (int i = 0; i < 2; i++) { eyes.add(part(Material.WHITE_CONCRETE)); pupils.add(part(Material.BLACK_CONCRETE)); lids.add(part(mood.skin)); brows.add(part(Material.BROWN_CONCRETE)); horns.add(part(Material.BONE_BLOCK)); horns.add(part(Material.BONE_BLOCK)); }
        for (int i = 0; i < 7; i++) mouth.add(part(Material.BLACK_CONCRETE));
        throat = part(Material.RED_NETHER_BRICKS);
        tick();
    }

    private BlockDisplay part(Material m) {
        return s.world.spawn(s.eye(), BlockDisplay.class, e -> { Stage.common(e); e.setBillboard(Display.Billboard.VERTICAL); e.setBlock(m.createBlockData()); });
    }

    Mood mood() { return mood; }

    void mood(Mood m) {
        if (m == mood) return;
        mood = m;
        for (var d : head) d.setBlock(m.skin.createBlockData());
        for (var d : lids) d.setBlock(m.skin.createBlockData());
        for (var d : pupils) d.setBlock((m == Mood.FURIOUS || m == Mood.STARING ? Material.REDSTONE_BLOCK : Material.BLACK_CONCRETE).createBlockData());
    }

    /** It says something: the mouth moves for a while. */
    void talk(int ticks) { talk = ticks; }

    /** Every four ticks. */
    void tick() {
        t += TICKS;
        talk -= TICKS;
        blink -= TICKS;
        if (blink < -TICKS) blink = 40 + rnd.nextInt(70);
        if (t % 28 == 0) { lookX = (rnd.nextDouble() - 0.5) * 0.3; lookY = (rnd.nextDouble() - 0.6) * 0.22; }
        boolean mad = mood == Mood.FURIOUS, stare = mood == Mood.STARING;
        slant += (mood.slant - slant) * 0.4; brow += (mood.brow - brow) * 0.4; curve += (mood.curve - curve) * 0.4;
        double wantLid = blink <= 0 && !stare ? 1 : mood.lid, wantOpen = talk > 0 ? t / TICKS % 2 == 0 ? 0.55 : 0.12 : mood.open;
        lid += (wantLid - lid) * 0.7; open += (wantOpen - open) * 0.7; horn += ((mad ? 1 : 0) - horn) * 0.3;
        double shake = mad ? (rnd.nextDouble() - 0.5) * 0.14 : 0, bob = Math.sin(t * 0.05) * 0.1 + shake, lx = stare ? 0 : lookX, ly = stare ? -0.12 : lookY;
        double[][] h = {{2.7, 1.9, 0.5}, {2.3, 2.3, 0.48}, {1.8, 2.6, 0.46}};
        for (int i = 0; i < 3; i++) put(head.get(i), shake, bob, 0, 0, h[i][0], h[i][1], h[i][2]);
        for (int i = 0; i < 2; i++) {
            double side = i == 0 ? -1 : 1, x = side * 0.58 + shake, y = 0.3 + bob, pp = 0.34 * mood.pupil;
            put(eyes.get(i), x, y, 0.27, 0, 0.72, 0.78, 0.1);
            put(pupils.get(i), x + lx, y + ly, 0.33, 0, pp, pp * 1.2, 0.08);
            put(lids.get(i), x, y + 0.39 - 0.4 * lid, 0.36, 0, 0.76, Math.max(0.01, 0.8 * lid), 0.1);
            put(brows.get(i), x, y + 0.6 + brow, 0.38, side * slant, 0.85, 0.17, 0.14);
            put(horns.get(i * 2), side * 0.85 + shake, bob + 1.15 + 0.35 * horn, 0, -side * 0.4, 0.34 * horn, 0.8 * horn, 0.3 * horn);
            put(horns.get(i * 2 + 1), side * 1.05 + shake, bob + 1.35 + 0.65 * horn, 0, side * 0.1, 0.2 * horn, 0.6 * horn, 0.2 * horn);
        }
        for (int i = 0; i < mouth.size(); i++) {
            double k = (i - 3) / 3.0;
            put(mouth.get(i), k * 0.72 + shake, -0.72 + bob + curve * 0.28 * k * k, 0.28, Math.atan(curve * 0.56 * k / 0.72), 0.27, 0.14 + open * 0.6 * (1 - k * k), 0.1);
        }
        put(throat, shake, -0.78 + bob - open * 0.12, 0.34, 0, 0.5 * Math.min(1, open * 3), 0.2 * open, 0.06);
        if (mad && t % 8 == 0) for (int side = -1; side <= 1; side += 2) s.world.spawnParticle(Particle.CAMPFIRE_COSY_SMOKE, s.eye().add(side * u * 1.2, u * 0.4, 0), 0, side * 0.6, 0.35, 0, 0.25);
        if (mad && t % 24 == 0) s.world.playSound(s.eye(), Sound.BLOCK_FIRE_EXTINGUISH, 2f, 0.6f);
    }

    private void put(BlockDisplay d, double x, double y, double z, double roll, double sx, double sy, double sz) {
        Stage.put(d, x * u, y * u, z * u, new Quaternionf().rotateZ((float) roll), Math.max(0.001, sx * u), Math.max(0.001, sy * u), Math.max(0.001, sz * u), TICKS);
    }
}
