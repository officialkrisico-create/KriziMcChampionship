package nl.kmc.blockball;

import nl.kmc.blockball.BallPhysics.Box;
import nl.kmc.game.api.arcade.TemporaryBlocks;
import nl.kmc.kmccore.fx.Boxes;
import nl.kmc.kmccore.fx.Effects;
import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.entity.Display;
import org.bukkit.entity.TextDisplay;
import org.bukkit.util.Transformation;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.*;

/** The show around one field: banners, lights when the teams come in, the seasons, mist and the power cut. */
final class MatchShow {

    enum Season {
        SPRING(Material.LIME_CONCRETE, Material.PINK_CONCRETE, Material.CHERRY_LEAVES, Material.PINK_CONCRETE),
        SUMMER(Material.GREEN_CONCRETE, Material.YELLOW_CONCRETE, Material.OAK_LEAVES, Material.LIME_CONCRETE),
        AUTUMN(Material.ORANGE_CONCRETE, Material.BROWN_CONCRETE, Material.ORANGE_WOOL, Material.RED_WOOL),
        WINTER(Material.SNOW_BLOCK, Material.LIGHT_BLUE_CONCRETE, Material.SNOW_BLOCK, Material.WHITE_CONCRETE);
        final Material light, dark, leaf, top;
        Season(Material light, Material dark, Material leaf, Material top) { this.light = light; this.dark = dark; this.leaf = leaf; this.top = top; }
        static Season after(int goals) { return values()[Math.floorMod(goals - 1, 4)]; }
    }

    private final World w;
    private final Box f;
    private final Box[] goals;
    private final Material[] paint;
    private final Effects effects;
    private final Location middle;
    private final Random rnd = new Random();
    private final TemporaryBlocks floor = new TemporaryBlocks();
    private final List<BlockDisplay> beams = new ArrayList<>(), frames = new ArrayList<>(), cloth = new ArrayList<>(), trees = new ArrayList<>();
    private final List<TextDisplay> names = new ArrayList<>();
    private final List<double[]> drift = new ArrayList<>();          // the patches of mist: where (0 to 1), and how fast
    private Material grassA, grassB;
    private Season season;
    private double waveAt = -1, waveX;
    private int age, lights, grow;
    boolean dark;

    MatchShow(World w, Box field, Box goalA, Box goalB, Material paintA, Material paintB, Effects effects) {
        this.w = w; f = field; goals = new Box[]{goalA, goalB}; paint = new Material[]{paintA, paintB}; this.effects = effects;
        middle = new Location(w, f.centerX(), f.minY(), f.centerZ());
    }

    Season season() { return season; }
    int changed() { return floor.size(); }
    private double dx(double x) { return x - middle.getX(); }
    private double dz(double z) { return z - middle.getZ(); }

    // ── Banners ───────────────────────────────────────────────────────────────

    /** Above its own goal hangs the cloth of every team, with its name. */
    void banners(String[] team) {
        for (int side = 0; side < 2; side++) {
            Box g = goals[side];
            boolean alongZ = Math.abs(g.centerX() - f.centerX()) >= Math.abs(g.centerZ() - f.centerZ());        // the goal looks along x
            int in = (int) Math.signum(alongZ ? f.centerX() - g.centerX() : f.centerZ() - g.centerZ());
            double x = alongZ ? in > 0 ? f.minX() - 0.5 : f.maxX() + 0.5 : g.centerX(), z = alongZ ? g.centerZ() : in > 0 ? f.minZ() - 0.5 : f.maxZ() + 0.5;
            for (int i = 0; i < 6; i++) { BlockDisplay d = Boxes.block(middle, paint[side]); d.setViewRange(5); cloth.add(d); }
            String name = team[side];
            TextDisplay t = w.spawn(new Location(w, x + (alongZ ? in * 0.45 : 0), f.maxY() + 0.55, z + (alongZ ? 0 : in * 0.45), alongZ ? -90f * in : in > 0 ? 0 : 180, 0), TextDisplay.class, d -> {
                Boxes.common(d);
                d.setViewRange(5);
                d.setText("§f§l" + ChatColor.stripColor(name));
                d.setLineWidth(1000);
                d.setBackgroundColor(Color.fromARGB(150, 0, 0, 0));
                d.setBillboard(Display.Billboard.FIXED);
                float s = (float) Math.min(4.2, 62.0 / Math.max(8, ChatColor.stripColor(name).length()) * 0.9);
                d.setTransformation(new Transformation(new Vector3f(), new Quaternionf(), new Vector3f(s), new Quaternionf()));
            });
            names.add(t);
        }
        hang(0);
    }

    private void hang(int ticks) {
        for (int side = 0; side < 2 && cloth.size() >= 12; side++) {
            Box g = goals[side];
            boolean alongZ = Math.abs(g.centerX() - f.centerX()) >= Math.abs(g.centerZ() - f.centerZ());
            boolean low = alongZ ? g.centerX() < f.centerX() : g.centerZ() < f.centerZ();
            for (int i = 0; i < 6; i++) {
                double at = (i - 2.5) * 1.6, sway = Math.sin(age * 0.09 + i * 0.9) * 0.14;
                double x = alongZ ? (low ? f.minX() - 0.5 : f.maxX() + 0.5) + sway : g.centerX() + at, z = alongZ ? g.centerZ() + at : (low ? f.minZ() - 0.5 : f.maxZ() + 0.5) + sway;
                Quaternionf q = new Quaternionf().rotateY((float) ((alongZ ? Math.PI / 2 : 0) + Math.cos(age * 0.09 + i * 0.9) * 0.08));
                Boxes.put(cloth.get(side * 6 + i), dx(x), f.maxY() - f.minY() + 1.15, dz(z), q, 1.62, 1.9, 0.08, ticks);
            }
        }
    }

    // ── Lights when the teams come in ─────────────────────────────────────────

    void entry(int ticks) {
        lights = ticks;
        for (int i = 0; i < 8; i++) { BlockDisplay d = Boxes.block(middle, Material.valueOf(paint[i % 2].name().replace("_CONCRETE", "_STAINED_GLASS"))); d.setViewRange(5); beams.add(d); }
    }

    private void sweep() {
        lights -= 2;
        if (lights <= 0) { beams.forEach(BlockDisplay::remove); beams.clear(); return; }
        double hx = (f.maxX() - f.minX()) / 2, hz = (f.maxZ() - f.minZ()) / 2, wide = 0.34 * Math.min(1, lights / 16.0);
        for (int i = 0; i < beams.size(); i++) {
            Vector3f from = new Vector3f((float) (((i & 1) == 0 ? -1 : 1) * hx * ((i & 4) == 0 ? 1 : 0.35)), 15, (float) (((i & 2) == 0 ? -1 : 1) * hz));
            double a = age * 0.07 + i * 0.8;
            Vector3f to = new Vector3f((float) (Math.cos(a) * hx * 0.75), 0, (float) (Math.sin(a * 1.3) * hz * 0.75)), way = new Vector3f(to).sub(from);
            Boxes.put(beams.get(i), (from.x + to.x) / 2, (from.y + to.y) / 2, (from.z + to.z) / 2, new Quaternionf().rotationTo(new Vector3f(0, 0, 1), way.normalize(new Vector3f())), wide, wide, way.length(), age < 4 ? 0 : 2);
        }
    }

    // ── The seasons ───────────────────────────────────────────────────────────

    /** A goal: the next season rolls over the field, from the goal where the ball went in. */
    void next(int goals, int inGoal) {
        season = Season.after(goals);
        waveAt = 0;
        waveX = inGoal;
        if (grassA == null) grass();
        if (trees.isEmpty()) for (int i = 0; i < 16; i++) trees.add(Boxes.block(middle, i % 4 == 0 ? Material.SPRUCE_LOG : season.leaf));
        for (int i = 0; i < trees.size(); i++) if (i % 4 != 0) trees.get(i).setBlock((i % 4 == 3 ? season.top : season.leaf).createBlockData());
        grow = 0;
        w.playSound(middle, switch (season) { case SPRING -> Sound.BLOCK_CHERRY_LEAVES_PLACE; case SUMMER -> Sound.BLOCK_BEACON_POWER_SELECT; case AUTUMN -> Sound.ITEM_ELYTRA_FLYING; case WINTER -> Sound.BLOCK_GLASS_BREAK; }, 1.5f, season == Season.AUTUMN ? 1.6f : 0.7f);
    }

    /** The two materials that lie there most are the grass; lines, goals and anything else stay as they are. */
    private void grass() {
        Map<Material, Integer> n = new HashMap<>();
        for (Block b : ground()) n.merge(b.getType(), 1, Integer::sum);
        List<Material> by = n.entrySet().stream().filter(e -> e.getKey().isSolid()).sorted((a, b) -> b.getValue() - a.getValue()).map(Map.Entry::getKey).toList();
        grassA = by.isEmpty() ? Material.AIR : by.get(0);
        grassB = by.size() < 2 ? grassA : by.get(1);
        for (Block b : ground()) { if (b.getType() == grassA) lawn.put(b, true); else if (b.getType() == grassB) lawn.put(b, false); }
    }
    private final Map<Block, Boolean> lawn = new LinkedHashMap<>();

    private List<Block> ground() {
        List<Block> l = new ArrayList<>();
        int y = (int) Math.floor(f.minY() - 0.5);
        for (int x = (int) Math.floor(f.minX() + 0.01); x < f.maxX() - 0.01; x++) for (int z = (int) Math.floor(f.minZ() + 0.01); z < f.maxZ() - 0.01; z++) l.add(w.getBlockAt(x, y, z));
        return l;
    }

    private void roll() {
        Box g = goals[(int) waveX];
        double was = waveAt;
        waveAt += 1.3;
        boolean some = false;
        for (var e : lawn.entrySet()) {
            double d = Math.hypot(e.getKey().getX() + 0.5 - g.centerX(), e.getKey().getZ() + 0.5 - g.centerZ());
            if (d >= waveAt) { some = true; continue; }
            if (d >= was) floor.set(e.getKey(), e.getValue() ? season.light : season.dark);
        }
        if (!some) waveAt = -1;
    }

    /** A tree on every corner of the field, in the colours of the season. */
    private void plant(int ticks) {
        double s = Math.min(1, grow / 14.0);
        s = s < 1 ? s * (1 + Math.sin(s * Math.PI) * 0.35) : 1;
        double h = f.maxY() - f.minY() + 1;
        for (int i = 0; i < trees.size() / 4; i++) {
            double x = (i & 1) == 0 ? f.minX() - 0.5 : f.maxX() + 0.5, z = (i & 2) == 0 ? f.minZ() - 0.5 : f.maxZ() + 0.5;
            double[][] p = {{0.7, 0.45, 1.4}, {1.9, 2.2, 1.3}, {2.9, 1.6, 1.0}, {3.6, 0.95, 0.6}};
            for (int k = 0; k < 4; k++) Boxes.put(trees.get(i * 4 + k), dx(x), h + p[k][0] * s, dz(z), new Quaternionf().rotateY(k * 0.5f + i), p[k][1] * s, p[k][2] * s, p[k][1] * s, ticks);
        }
    }

    private void weather() {
        if (season == null) return;
        double x = f.centerX(), y = f.maxY() - 0.5, z = f.centerZ(), sx = (f.maxX() - f.minX()) / 3.2, sz = (f.maxZ() - f.minZ()) / 3.2;
        switch (season) {
            case SPRING -> w.spawnParticle(Particle.CHERRY_LEAVES, x, y, z, 5, sx, 0.2, sz, 0);
            case SUMMER -> w.spawnParticle(Particle.END_ROD, x, y, z, 2, sx, 0.4, sz, 0.01);
            case AUTUMN -> w.spawnParticle(Particle.FALLING_DUST, x, y, z, 7, sx, 0.2, sz, 0, (rnd.nextBoolean() ? Material.ORANGE_CONCRETE : Material.RED_TERRACOTTA).createBlockData());
            case WINTER -> w.spawnParticle(Particle.SNOWFLAKE, x, y, z, 8, sx, 0.3, sz, 0.02);
        }
    }

    // ── Mist ──────────────────────────────────────────────────────────────────

    void mist() {
        for (int i = 0; i < 7; i++) drift.add(new double[]{rnd.nextDouble(), rnd.nextDouble(), 0.0012 + rnd.nextDouble() * 0.0018});
    }

    private void blow() {
        double lx = f.maxX() - f.minX(), lz = f.maxZ() - f.minZ();
        for (double[] m : drift) {                                                          // soft clouds that roll over the field, as high as the ball
            double t = (m[0] + age * m[2]) % 1;
            w.spawnParticle(Particle.CLOUD, f.minX() + t * lx, f.minY() + 0.7, f.minZ() + (0.1 + 0.8 * m[1]) * lz, 5, lx * 0.07, 0.3, lz * 0.1, 0.003);
        }
    }

    // ── The power cut ─────────────────────────────────────────────────────────

    /** Only the goals give light, and the ball (the manager takes care of that one). */
    void dark(boolean on) {
        dark = on;
        frames.forEach(BlockDisplay::remove);
        frames.clear();
        w.playSound(middle, on ? Sound.BLOCK_BEACON_DEACTIVATE : Sound.BLOCK_BEACON_ACTIVATE, 2f, on ? 0.6f : 1.3f);
        if (!on) return;
        for (int side = 0; side < 2; side++) {
            Box g = goals[side];
            boolean alongZ = Math.abs(g.centerX() - f.centerX()) >= Math.abs(g.centerZ() - f.centerZ());
            double x = g.centerX() < f.centerX() ? g.maxX() : g.minX(), z = g.centerZ() < f.centerZ() ? g.maxZ() : g.minZ(), wide = alongZ ? g.maxZ() - g.minZ() : g.maxX() - g.minX(), high = g.maxY() - g.minY();
            for (int i = 0; i < 3; i++) {
                BlockDisplay d = Boxes.block(middle, paint[side]);
                d.setGlowing(true);
                double at = i == 0 ? 0 : (i == 1 ? -1 : 1) * wide / 2, h = i == 0 ? high : high / 2;
                Boxes.put(d, dx(alongZ ? x : g.centerX() + at), h, dz(alongZ ? g.centerZ() + at : z), new Quaternionf(), i == 0 && !alongZ ? wide : 0.12, i == 0 ? 0.12 : high, i == 0 && alongZ ? wide : 0.12, 0);
                frames.add(d);
            }
        }
    }

    // ── Loop ──────────────────────────────────────────────────────────────────

    void tick() {
        age += 2;
        if (lights > 0) sweep();
        if (age % 4 == 0) hang(4);
        if (waveAt >= 0) roll();
        if (grow < 16 && !trees.isEmpty()) { grow += 2; plant(2); }
        if (age % 6 == 0) weather();
        if (!drift.isEmpty() && age % 4 == 0) blow();
    }

    void clear() {
        for (List<BlockDisplay> l : List.of(beams, frames, cloth, trees)) { l.forEach(BlockDisplay::remove); l.clear(); }
        names.forEach(TextDisplay::remove);
        names.clear();
        lawn.clear();
        drift.clear();
        floor.restoreAll();
        waveAt = -1;
        lights = 0;
    }
}
