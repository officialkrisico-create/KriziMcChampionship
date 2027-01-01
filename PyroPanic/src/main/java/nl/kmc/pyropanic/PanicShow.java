package nl.kmc.pyropanic;

import nl.kmc.kmccore.fx.Boxes;
import nl.kmc.kmccore.fx.Effects;
import nl.kmc.kmccore.fx.FxMath;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.Display;
import org.bukkit.entity.Player;
import org.bukkit.entity.TextDisplay;
import org.bukkit.plugin.java.JavaPlugin;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.*;
import java.util.function.IntFunction;

/**
 * Everything you see that is not a tile: the pattern drawn in the sky, the dragon, the screamer, the firecrackers, loose tiles, the
 * residents on their balconies, the wind and the power cut. It never decides anything; the game gives it a tick every two ticks.
 */
final class PanicShow {

    static final int STEP = 2, SKY = 15, RESIDENTS = 40;

    private interface Scene { /** @return false when it is over */ boolean show(); void stop(); }

    private final JavaPlugin plugin;
    private final World w;
    private final int cx, cz, floorY, half;
    private final Effects fx;
    private final Random rnd = new Random();
    private final List<Scene> scenes = new ArrayList<>(), fresh = new ArrayList<>();
    private int scanX = -OUT;
    private static final int OUT = 64;

    PanicShow(JavaPlugin plugin, World w, int cx, int cz, int floorY, int half) {
        this.plugin = plugin; this.w = w; this.cx = cx; this.cz = cz; this.floorY = floorY; this.half = half;
        fx = new Effects(plugin, () -> false);
    }

    private Location at(double x, double y, double z) { return new Location(w, cx + x + 0.5, floorY + 1 + y, cz + z + 0.5); }
    private Location mid() { return at(0, 0, 0); }
    private void add(Scene s) { fresh.add(s); }

    void tick() {
        scan();
        lights();
        scenes.addAll(fresh);
        fresh.clear();
        for (Scene s : List.copyOf(scenes)) if (!s.show()) { s.stop(); scenes.remove(s); }
    }

    void clear() {
        lightsNow(true);
        scenes.forEach(Scene::stop);
        fresh.forEach(Scene::stop);
        scenes.clear();
        fresh.clear();
        fx.clear();
    }

    private abstract static class Parts implements Scene {
        final List<Display> parts = new ArrayList<>();
        int age;
        <D extends Display> D keep(D d) { d.setViewRange(4); d.setBrightness(new Display.Brightness(15, 15)); parts.add(d); return d; }
        @Override public void stop() { parts.forEach(Display::remove); }
    }

    // ── The pattern in the sky ────────────────────────────────────────────────

    private static Material glass(Material m) {
        Material g = m.name().endsWith("_CONCRETE") ? Material.matchMaterial(m.name().replace("_CONCRETE", "_STAINED_GLASS")) : null;
        return g == null ? m : g;
    }

    /**
     * The rocket draws where it will land: high above the roof, and the drawing comes down with it. {@code until}: ticks until it hits;
     * {@code gone}: from when nobody may see it any more; {@code falls} false: it stays in the sky, because the tiles are hit one after the other.
     */
    void picture(BitSet tiles, IntFunction<Material> of, int until, int gone, boolean falls, double[] blown, int gust) {
        int size = 2 * half + 1;
        List<Material> kinds = new ArrayList<>();
        int[][] grid = new int[size][size];
        for (int[] g : grid) Arrays.fill(g, -1);
        for (int i = tiles.nextSetBit(0); i >= 0; i = tiles.nextSetBit(i + 1)) {
            Material m = glass(of.apply(i));
            if (!kinds.contains(m)) kinds.add(m);
            grid[Roof.x(i) + half][Roof.z(i) + half] = kinds.indexOf(m);
        }
        List<FxMath.Slab> slabs = new ArrayList<>(FxMath.merge(grid));
        slabs.removeIf(s -> s.what() < 0);
        if (slabs.isEmpty()) return;
        add(new Parts() {
            @Override public boolean show() {
                if (age == 0) for (FxMath.Slab s : slabs) Boxes.hide(keep(Boxes.block(mid(), kinds.get(s.what()))));
                int draw = Math.min(10, until / 4);
                if (age <= draw) for (int i = 0; i < slabs.size(); i++) if (i * draw / slabs.size() / STEP == age / STEP) put(i, SKY, 1, 0, 6);   // piece by piece
                if (blown != null && age >= gust - 8 && age < gust - 8 + STEP) for (int i = 0; i < slabs.size(); i++) put(i, SKY - 3, 1, 1, 10);
                int down = Math.max(draw + 6, blown == null ? until / 3 : gust + 4);
                if (falls && age >= down && age < down + STEP) for (int i = 0; i < slabs.size(); i++) put(i, 0.15, 1, 1, until - down);
                if (!falls && age >= until && age < until + STEP) for (int i = 0; i < slabs.size(); i++) put(i, SKY + 3, 0.02, 1, 16);
                age += STEP;
                return age < Math.min(gone, falls ? until : until + 18);
            }
            private void put(int i, double y, double size, double moved, int ticks) {
                FxMath.Slab s = slabs.get(i);
                double dx = blown == null ? 0 : blown[0] * moved, dz = blown == null ? 0 : blown[1] * moved;
                Boxes.put(parts.get(i), s.x() - half + (s.w() - 1) / 2.0 + dx, y, s.z() - half + (s.d() - 1) / 2.0 + dz, new Quaternionf(), (s.w() - 0.12) * size, 0.1, (s.d() - 0.12) * size, ticks);
            }
        });
    }

    // ── Attacks that run over the roof ────────────────────────────────────────

    /** {@code first}: ticks until the first tiles are hit, {@code length}: how long it takes from there to the last ones. */
    void runner(Pattern p, Pattern.Shape s, Material colour, int first, int length) {
        List<double[]> path = s.path;
        if (path.isEmpty()) return;
        switch (p) {
            case DRAGON -> dragon(path, first, length);
            case SCREAMER -> screamer(path, first, length);
            case CRACKERS -> crackers(path, colour, first, length);
            case LINE -> line(s, first, length);
            case BLOOM -> bloom(path.get(0), colour, first, length);
            case CART -> cart(s, first, length);
            default -> { }
        }
    }

    /** Where something is at {@code t} (0..1 over the roof; before and after that it goes straight on). */
    static double[] along(List<double[]> path, double t) {
        double[] a = path.get(0), b = path.get(path.size() - 1);
        if (path.size() == 1) return a.clone();
        if (t <= a[2]) { double[] n = path.get(1); double k = (t - a[2]) / Math.max(1e-6, n[2] - a[2]); return new double[]{a[0] + (n[0] - a[0]) * k, a[1] + (n[1] - a[1]) * k}; }
        if (t >= b[2]) { double[] n = path.get(path.size() - 2); double k = (t - b[2]) / Math.max(1e-6, b[2] - n[2]); return new double[]{b[0] + (b[0] - n[0]) * k, b[1] + (b[1] - n[1]) * k}; }
        int i = 1;
        while (path.get(i)[2] < t) i++;
        a = path.get(i - 1);
        b = path.get(i);
        double k = (t - a[2]) / Math.max(1e-6, b[2] - a[2]);
        return new double[]{a[0] + (b[0] - a[0]) * k, a[1] + (b[1] - a[1]) * k};
    }

    private static Quaternionf looking(double dx, double dy, double dz) {
        Vector3f v = new Vector3f((float) dx, (float) dy, (float) dz);
        return v.lengthSquared() < 1e-6 ? new Quaternionf() : new Quaternionf().rotationTo(new Vector3f(0, 0, 1), v.normalize());
    }

    private void dragon(List<double[]> path, int first, int length) {
        add(new Parts() {
            static final int BODY = 16;
            @Override public boolean show() {
                if (age == 0) {
                    for (int i = 0; i < BODY; i++) { keep(Boxes.block(mid(), i % 2 == 0 ? Material.PURPLE_CONCRETE : Material.MAGENTA_CONCRETE)); keep(Boxes.block(mid(), Material.GOLD_BLOCK)); }
                    for (int i = 0; i < 6; i++) keep(Boxes.block(mid(), i < 2 ? Material.GLOWSTONE : i < 4 ? Material.GOLD_BLOCK : Material.ORANGE_STAINED_GLASS));
                    w.playSound(at(0, 6, 0), Sound.ENTITY_ENDER_DRAGON_GROWL, 2f, 1.3f);
                }
                double per = 1.0 / Math.max(1, length), t = (age - first) * per;
                double[] head = null, next = null;
                for (int i = 0; i < BODY; i++) {
                    double u = t - i * per * 1.7;
                    double[] a = along(path, u), b = along(path, u + per);
                    double y = high(u), dy = high(u + per) - y, size = i == 0 ? 2.1 : 1.7 * (1 - i / (BODY + 4.0));
                    Quaternionf q = looking(b[0] - a[0], dy, b[1] - a[1]);
                    Vector3f up = q.transform(new Vector3f(0, (float) (size * 0.6), 0));
                    int k = age == 0 ? 0 : STEP;
                    Boxes.put(parts.get(i * 2), a[0], y, a[1], q, size, size * 0.85, i == 0 ? 2.4 : 1.9, k);
                    Boxes.put(parts.get(i * 2 + 1), a[0] + up.x, y + up.y, a[1] + up.z, q, 0.2, size * 0.6, 0.9, k);
                    if (i == 0) { head = new double[]{a[0], y, a[1]}; next = new double[]{b[0] - a[0], dy, b[1] - a[1]}; }
                }
                Quaternionf q = looking(next[0], next[1], next[2]);
                double jaw = Math.sin(age * 0.5) * 0.2 + 0.3;
                double[][] bits = {{-0.6, 0.5, 1.15, 0.45, 0.45, 0.2}, {0.6, 0.5, 1.15, 0.45, 0.45, 0.2}, {-0.7, 1.3, -0.3, 0.25, 1.1, 0.25}, {0.7, 1.3, -0.3, 0.25, 1.1, 0.25}, {0, -0.2, 1.9, 1.3, 0.6, 1.4}, {0, -0.7 - jaw, 1.7, 1.2, 0.25, 1.4}};
                for (int i = 0; i < 6; i++) {
                    Vector3f v = q.transform(new Vector3f((float) bits[i][0], (float) bits[i][1], (float) bits[i][2]));
                    Boxes.put(parts.get(BODY * 2 + i), head[0] + v.x, head[1] + v.y, head[2] + v.z, q, bits[i][3], bits[i][4], bits[i][5], age == 0 ? 0 : STEP);
                }
                if (t > -0.1 && t < 1.1) { w.spawnParticle(Particle.FLAME, at(head[0], 1.2, head[2]), 14, 1.6, 0.6, 1.6, 0.04); w.spawnParticle(Particle.FIREWORK, at(head[0], head[1], head[2]), 5, 0.5, 0.5, 0.5, 0.1); }
                if (age % 10 == 0) w.playSound(at(head[0], head[1], head[2]), Sound.ENTITY_ENDER_DRAGON_FLAP, 1.5f, 0.9f);
                age += STEP;
                return age < first + length * 2.6 + 10;
            }
            private double high(double u) { double out = Math.max(0, Math.max(-u, u - 1)); return 5.2 + Math.sin(u * 9) * 0.8 + out * out * 9; }
        });
    }

    private void screamer(List<double[]> path, int first, int length) {
        add(new Parts() {
            @Override public boolean show() {
                if (age == 0) for (Material m : new Material[]{Material.PINK_CONCRETE, Material.WHITE_CONCRETE, Material.RED_CONCRETE, Material.GLOWSTONE, Material.PINK_STAINED_GLASS, Material.PINK_STAINED_GLASS, Material.PINK_STAINED_GLASS}) keep(Boxes.block(mid(), m));
                double per = 1.0 / Math.max(1, length), t = Math.max(0, (age - first) * per);
                boolean flies = age >= first;
                double[] a = along(path, t), b = along(path, t + per * 2);
                Quaternionf q = looking(b[0] - a[0], flies ? 0 : 0.9, b[1] - a[1]).rotateZ(age * 0.6f);
                double shake = flies ? 0 : Math.sin(age * 2.1) * 0.08, y = flies ? 1.1 : 0.9;
                double[][] bits = {{0, 0, 0.7, 1.5}, {0, 0, 0.72, 0.3}, {0, 1, 0.45, 0.6}, {0, -0.95, 0.4, 0.5}};
                for (int i = 0; i < 4; i++) { Vector3f v = q.transform(new Vector3f(0, 0, (float) bits[i][1])); Boxes.put(parts.get(i), a[0] + v.x + shake, y + v.y, a[1] + v.z, q, bits[i][2], bits[i][2], bits[i][3], age == 0 ? 0 : STEP); }
                for (int i = 0; i < 3; i++) { double[] c = along(path, Math.max(0, t - per * 2.5 * (i + 1))); Boxes.put(parts.get(4 + i), c[0], y, c[1], q, 0.6 - i * 0.15, 0.6 - i * 0.15, 1.6, age == 0 ? 0 : STEP); }
                w.spawnParticle(Particle.FIREWORK, at(a[0], y, a[1]), flies ? 5 : 2, 0.2, 0.2, 0.2, 0.08);
                if (flies && age % 4 == 0) w.playSound(at(a[0], 1, a[1]), Sound.ENTITY_GHAST_SCREAM, 0.5f, 1.8f); else if (age == 0) w.playSound(at(a[0], 1, a[1]), Sound.ENTITY_TNT_PRIMED, 1.5f, 1.6f);
                age += STEP;
                if (age < first + length + 4) return true;
                fx.sparks(at(a[0], 1, a[1]), 20);
                return false;
            }
        });
    }

    private void crackers(List<double[]> path, Material colour, int first, int length) {
        add(new Parts() {
            final boolean[] gone = new boolean[path.size()];
            @Override public boolean show() {
                if (age == 0) {
                    for (double[] c : path) for (int k = 0; k < 3; k++) { var d = keep(Boxes.block(mid(), k == 1 ? Material.RED_CONCRETE : Material.RED_TERRACOTTA)); Boxes.put(d, c[0] + (k - 1) * 0.55, 0.55, c[1] + (k == 1 ? 0.35 : 0), new Quaternionf().rotateY(k), 0.5, 1.1, 0.5, 0); }
                    for (int i = 0; i + 1 < path.size(); i++) { double[] a = path.get(i), b = path.get(i + 1); Boxes.put(keep(Boxes.block(mid(), Material.BROWN_CONCRETE)), (a[0] + b[0]) / 2, 0.08, (a[1] + b[1]) / 2, looking(b[0] - a[0], 0, b[1] - a[1]), 0.12, 0.12, Math.hypot(b[0] - a[0], b[1] - a[1]), 0); }
                }
                double t = (age - first) / (double) Math.max(1, length);
                for (int i = 0; i < gone.length; i++) if (!gone[i] && t >= path.get(i)[2]) {
                    gone[i] = true;
                    for (int k = 0; k < 3; k++) Boxes.hide(parts.get(i * 3 + k));
                    Location l = at(path.get(i)[0], 0.3, path.get(i)[1]);
                    w.spawnParticle(Particle.EXPLOSION, l, 2, 0.6, 0.3, 0.6);
                    fx.chunks(l, List.of(Material.RED_CONCRETE, colour, Material.YELLOW_CONCRETE), 6, 1.2, 0.25);
                }
                double[] s = along(path, Math.max(0, Math.min(1, t)));                          // the spark that runs along the fuse
                w.spawnParticle(Particle.FIREWORK, at(s[0], 0.3, s[1]), 4, 0.1, 0.1, 0.1, 0.06);
                if (age % 6 == 0) w.playSound(at(s[0], 0, s[1]), Sound.ENTITY_CREEPER_PRIMED, 0.6f, 1.8f);
                age += STEP;
                return age < first + length + 6;
            }
        });
    }

    private void line(Pattern.Shape s, int first, int length) {
        add(new Parts() {
            final int wide = 2 * s.half + 1;
            @Override public boolean show() {
                if (age == 0) for (int i = 0; i < wide; i++) keep(Boxes.block(mid(), i % 2 == 0 ? Material.RED_CONCRETE : Material.LIGHT_BLUE_CONCRETE));
                double t = Math.max(-0.02, (age - first) / (double) Math.max(1, length)), far = -s.half + 2 * s.half * t;
                boolean flip = s.side >= 2;
                int row = (int) Math.round(Math.max(-s.half, Math.min(s.half, far)));
                for (int i = 0; i < wide; i++) {
                    int a = i - s.half, b = flip ? -row : row;
                    boolean hits = s.side % 2 == 0 ? s.tiles.get(Roof.index(a, b)) : s.tiles.get(Roof.index(b, a));
                    double z = flip ? -far : far, y = hits ? 0.35 + Math.abs(Math.sin(age * 0.5 + i * 0.9)) * 0.5 : 3.6, turn = Math.sin(age * 0.4 + i) * 0.5;  // over the gaps the string hangs high: there you can pass
                    Boxes.put(parts.get(i), s.side % 2 == 0 ? a : z, y, s.side % 2 == 0 ? z : a, new Quaternionf().rotateY(s.side % 2 == 0 ? 0 : (float) (Math.PI / 2)).rotateX((float) turn), 0.85, 0.35, 0.35, age == 0 ? 0 : STEP);
                    if (hits && age >= first && rnd.nextInt(5) == 0) w.spawnParticle(Particle.EXPLOSION, at(s.side % 2 == 0 ? a : z, 0.4, s.side % 2 == 0 ? z : a), 1);
                }
                if (age >= first && age % 4 == 0) w.playSound(at(0, 1, 0), Sound.ENTITY_FIREWORK_ROCKET_BLAST, 1.2f, 1.2f + rnd.nextFloat() * 0.6f);
                age += STEP;
                return age < first + length + 4;
            }
        });
    }

    private void bloom(double[] mid, Material colour, int first, int length) {
        add(new Parts() {
            @Override public boolean show() {
                if (age == 0) { keep(Boxes.block(mid(), Material.YELLOW_CONCRETE)); for (int i = 0; i < 10; i++) keep(Boxes.block(mid(), i % 2 == 0 ? colour : Material.PINK_CONCRETE)); }
                double k = Math.min(1, age / (double) first), turn = age * (0.05 + k * 0.5), size = 0.4 + k * 1.3;
                Boxes.put(parts.get(0), mid[0], 0.5 + k * 0.4, mid[1], new Quaternionf().rotateY((float) turn), size * 0.7, 0.4, size * 0.7, age == 0 ? 0 : STEP);
                for (int i = 0; i < 10; i++) {
                    Quaternionf q = new Quaternionf().rotateY((float) (turn + i * Math.PI / 5)).rotateX((float) (-0.6 + k * 0.4));
                    Vector3f v = q.transform(new Vector3f(0, 0, (float) size));
                    Boxes.put(parts.get(1 + i), mid[0] + v.x, 0.5 + k * 0.4 + v.y, mid[1] + v.z, q, 0.45 * size, 0.12, 1.1 * size, age == 0 ? 0 : STEP);
                }
                w.spawnParticle(Particle.FIREWORK, at(mid[0], 0.6, mid[1]), 6, 0.2, 0.1, 0.2, 0.05 + k * 0.2);
                if (age == first) fx.shockwave(at(mid[0], 0, mid[1]), half + 2, length + 6, colour);
                if (age % 4 == 0) w.playSound(at(mid[0], 0, mid[1]), Sound.BLOCK_NOTE_BLOCK_FLUTE, 0.8f, (float) Math.min(2, 0.5 + k * 1.5));
                age += STEP;
                return age < first + length + 4;
            }
        });
    }

    /** A cart full of fireworks drives up, tips over, and everything in it shoots over the roof. */
    private void cart(Pattern.Shape s, int first, int length) {
        add(new Parts() {
            @Override public boolean show() {
                int n = s.path.size();
                if (age == 0) {
                    keep(Boxes.block(mid(), Material.SPRUCE_PLANKS));
                    for (int i = 0; i < 2; i++) keep(Boxes.block(mid(), Material.DARK_OAK_LOG));
                    for (int i = 0; i < 6; i++) keep(Boxes.block(mid(), new Material[]{Material.RED_CONCRETE, Material.YELLOW_CONCRETE, Material.BLUE_CONCRETE, Material.LIME_CONCRETE, Material.ORANGE_CONCRETE, Material.MAGENTA_CONCRETE}[i]));
                    for (int i = 1; i < n; i++) Boxes.hide(keep(Boxes.block(mid(), new Material[]{Material.RED_CONCRETE, Material.YELLOW_CONCRETE, Material.BLUE_CONCRETE}[i % 3])));
                }
                double[] e = s.path.get(0);
                double in = Math.hypot(e[0], e[1]), ux = e[0] / in, uz = e[1] / in, come = FxMath.easeOut(age / (first * 0.6)), tip = Math.max(0, Math.min(1, (age - first * 0.6) / (first * 0.35)));
                double x = e[0] + ux * (1 - come) * 16, z = e[1] + uz * (1 - come) * 16, y = 0.9 + (1 - come) * 3;
                Quaternionf q = looking(-ux, 0, -uz).rotateX((float) (tip * tip * 1.5));
                double[][] bits = {{0, 0, 0, 2.4, 0.9, 3.2}, {0, -0.5, 1, 2.9, 0.8, 0.8}, {0, -0.5, -1, 2.9, 0.8, 0.8}};
                for (int i = 0; i < 9; i++) {
                    double[] b = i < 3 ? bits[i] : new double[]{(i - 3) % 3 * 0.7 - 0.7, 0.9, (i - 3) / 3 * 1.2 - 0.6, 0.45, 1.3, 0.45};
                    Vector3f v = q.transform(new Vector3f((float) b[0], (float) b[1], (float) b[2]));
                    boolean shot = i >= 3 && age >= first;
                    if (shot) Boxes.hide(parts.get(i)); else Boxes.put(parts.get(i), x + v.x, y + v.y, z + v.z, q, b[3], b[4], b[5], age == 0 ? 0 : STEP);
                }
                if (age == 0) w.playSound(at(x, 0, z), Sound.ENTITY_MINECART_RIDING, 2f, 0.7f);
                if (tip > 0 && tip < 1 && age % 6 == 0) w.playSound(at(x, 0, z), Sound.BLOCK_WOOD_BREAK, 1.5f, 0.6f);
                if (age >= first) for (int i = 1; i < n; i++) {
                    double[] to = s.path.get(i);
                    double t = Math.min(1, (age - first) / (double) Math.max(1, length) / Math.max(0.05, to[2]));
                    if (t >= 1) { Boxes.hide(parts.get(8 + i)); continue; }
                    double px = e[0] + (to[0] - e[0]) * t, pz = e[1] + (to[1] - e[1]) * t;
                    Boxes.put(parts.get(8 + i), px, 0.7, pz, looking(to[0] - e[0], 0, to[1] - e[1]).rotateZ(age * 0.5f), 0.4, 0.4, 1.5, age == first ? 0 : STEP);
                    w.spawnParticle(Particle.FIREWORK, at(px, 0.6, pz), 3, 0.1, 0.1, 0.1, 0.05);
                }
                age += STEP;
                return age < first + length + 16;
            }
        });
    }

    // ── Hits ──────────────────────────────────────────────────────────────────

    /** Roof tiles jump out of their places, tumble and fall back; near the edge they fall off the roof. */
    void tiles(BitSet hit, IntFunction<Material> of, int most) {
        List<int[]> l = new ArrayList<>();
        for (int i = hit.nextSetBit(0); i >= 0; i = hit.nextSetBit(i + 1)) l.add(new int[]{Roof.x(i), Roof.z(i), i});
        Collections.shuffle(l, rnd);
        List<int[]> go = l.subList(0, Math.min(most, l.size()));
        add(new Parts() {
            final double[][] v = new double[go.size()][];
            @Override public boolean show() {
                boolean more = false;
                for (int i = 0; i < go.size(); i++) {
                    int[] c = go.get(i);
                    if (age == 0) { var d = keep(Boxes.block(mid(), of.apply(c[2]))); d.setBrightness(null); double far = Math.max(1, Math.hypot(c[0], c[1])); v[i] = new double[]{c[0] / far * 0.07, 0.4 + rnd.nextDouble() * 0.3, c[1] / far * 0.07, rnd.nextDouble() * 0.5 - 0.25}; }
                    double up = v[i][1] * age - FxMath.GRAVITY * age * age / 2, x = c[0] + v[i][0] * age, z = c[1] + v[i][2] * age;
                    boolean roof = Math.max(Math.abs(x), Math.abs(z)) <= half + 0.5;
                    if (up < 0 && (roof || up < -14)) { Boxes.hide(parts.get(i)); continue; }
                    more = true;
                    Boxes.put(parts.get(i), x, up + 0.1, z, new Quaternionf().rotateXYZ((float) (age * v[i][3]), (float) (age * 0.1), (float) (age * v[i][3] * 0.6)), 0.94, 0.2, 0.94, age == 0 ? 0 : STEP);
                }
                age += STEP;
                return more;
            }
        });
    }

    // ── Wind ──────────────────────────────────────────────────────────────────

    /** A gust: white streaks race over the roof the way the pattern goes. */
    void gust(double[] to, int from) {
        double far = Math.max(0.1, Math.hypot(to[0], to[1])), ux = to[0] / far, uz = to[1] / far;
        add(new Parts() {
            final double[][] s = new double[20][];
            @Override public boolean show() {
                if (age == from) {
                    for (int i = 0; i < s.length; i++) { s[i] = new double[]{rnd.nextDouble() * 2 * half - half, 1 + rnd.nextDouble() * 6, rnd.nextInt(14)}; Boxes.hide(keep(Boxes.block(mid(), Material.WHITE_STAINED_GLASS))); }
                    for (Player p : w.getPlayers()) p.playSound(p.getLocation(), Sound.ENTITY_BREEZE_WIND_BURST, 1f, 0.7f);
                }
                if (age >= from) for (int i = 0; i < s.length; i++) {
                    double t = (age - from - s[i][2]) / 16, d = (t * 2 - 1) * (half + 6);
                    if (t < 0 || t > 1) { Boxes.hide(parts.get(i)); continue; }
                    Boxes.put(parts.get(i), ux * d - uz * s[i][0], s[i][1] + Math.sin(t * 6 + i) * 0.4, uz * d + ux * s[i][0], looking(ux, 0, uz), 0.08, 0.08, 4 + i % 3, STEP);
                }
                age += STEP;
                return age < from + 32;
            }
        });
    }

    // ── Residents ─────────────────────────────────────────────────────────────

    private final List<double[]> homes = new ArrayList<>();
    private int cheer;
    private boolean living;

    /** Who lives here comes out to watch. */
    private void residents() {
        living = true;
        if (homes.isEmpty()) return;
        Collections.shuffle(homes, new Random(5));
        List<double[]> who = homes.subList(0, Math.min(RESIDENTS, homes.size()));
        Material[] coats = {Material.RED_CONCRETE, Material.BLUE_CONCRETE, Material.GREEN_CONCRETE, Material.ORANGE_CONCRETE, Material.PURPLE_CONCRETE, Material.CYAN_CONCRETE, Material.YELLOW_CONCRETE};
        add(new Parts() {
            @Override public boolean show() {
                if (age == 0) for (int i = 0; i < who.size(); i++) for (int k = 0; k < 4; k++) {
                    Display d = k == 1 ? Boxes.item(mid(), Material.PLAYER_HEAD) : Boxes.block(mid(), coats[i % coats.length]);
                    d.setViewRange(4);
                    parts.add(d);
                }
                boolean wild = cheer > 0;
                if (age % (wild ? 6 : 24) == 0) for (int i = 0; i < who.size(); i++) {
                    double[] h = who.get(i);
                    boolean up = (age / 6 + i) % 2 == 0;
                    double jump = wild && up ? 0.35 : 0, arm = wild ? up ? 2.9 : 2.3 : 0.15 + (age / 24 + i) % 2 * 0.15;
                    Quaternionf q = looking(-h[0], 0, -h[2]);
                    int t = age == 0 ? 0 : wild ? 6 : 20;
                    put(i * 4, h, q, 0, 0.75 + jump, 0, new Quaternionf(), 0.55, 1.4, 0.32, t);
                    put(i * 4 + 1, h, q, 0, 1.75 + jump, 0, new Quaternionf().rotateY((float) Math.PI), 1, 1, 1, t);
                    for (int s = -1; s <= 1; s += 2) put(i * 4 + (s < 0 ? 2 : 3), h, q, s * (0.38 + Math.sin(arm) * 0.3), 1.35 + jump - Math.cos(arm) * 0.32, 0, new Quaternionf().rotateZ((float) (s * arm)), 0.2, 0.7, 0.22, t);
                }
                if (cheer > 0) cheer -= STEP;
                age += STEP;
                return true;
            }
            private void put(int i, double[] h, Quaternionf q, double x, double y, double z, Quaternionf own, double sx, double sy, double sz, int t) {
                Vector3f v = q.transform(new Vector3f((float) x, (float) y, (float) z));
                Boxes.put(parts.get(i), h[0] + v.x, h[1] - 1 + v.y, h[2] + v.z, new Quaternionf(q).mul(own), sx, sy, sz, t);
            }
        });
    }

    void cheer(int ticks) {
        cheer = Math.max(cheer, ticks);
        for (int s = 0; s < 4; s++) { double a = s * Math.PI / 2; w.playSound(at(Math.cos(a) * (half + 12), 0, Math.sin(a) * (half + 12)), Sound.ENTITY_VILLAGER_CELEBRATE, 2f, 0.8f + s * 0.15f); }
    }

    /** They count along: a big number over each row of houses. */
    void count(int number) {
        cheer = Math.max(cheer, 18);
        for (int s = 0; s < 4; s++) w.playSound(at(s < 2 ? 0 : (s * 2 - 5) * (half + 12), 0, s < 2 ? (s * 2 - 1) * (half + 12) : 0), Sound.ENTITY_VILLAGER_YES, 2f, 0.9f + s * 0.1f);
        add(new Parts() {
            @Override public boolean show() {
                if (age == 0) for (int s = 0; s < 4; s++) {
                    TextDisplay d = keep(w.spawn(mid(), TextDisplay.class, t -> { Boxes.common(t); t.text(net.kyori.adventure.text.Component.text(number, net.kyori.adventure.text.format.NamedTextColor.GOLD, net.kyori.adventure.text.format.TextDecoration.BOLD)); t.setBackgroundColor(org.bukkit.Color.fromARGB(0)); t.setBillboard(Display.Billboard.CENTER); }));
                    d.setTeleportDuration(0);
                    double a = s * Math.PI / 2;
                    d.teleport(at(Math.cos(a) * (half + 20), 8, Math.sin(a) * (half + 20)));
                    d.setInterpolationDuration(0);
                    size(d, 2, 0);
                }
                if (age == STEP) for (Display d : parts) size(d, 22, 5);
                if (age == 14) for (Display d : parts) size(d, 0.1, 6);
                age += STEP;
                return age < 22;
            }
            private void size(Display d, double s, int t) {
                d.setInterpolationDelay(0);
                d.setInterpolationDuration(t);
                d.setTransformation(new org.bukkit.util.Transformation(new Vector3f(0, (float) (-s * 0.14), 0), new Quaternionf(), new Vector3f((float) s), new Quaternionf()));
            }
        });
    }

    // ── The power cut ─────────────────────────────────────────────────────────

    private static final Set<Material> LAMPS = EnumSet.of(Material.OCHRE_FROGLIGHT, Material.PEARLESCENT_FROGLIGHT, Material.VERDANT_FROGLIGHT, Material.SEA_LANTERN, Material.SHROOMLIGHT, Material.GLOWSTONE);
    private record Lamp(Block at, BlockData on, BlockData off) { }
    private final List<Lamp> lamps = new ArrayList<>();
    private boolean dark;
    private int out;                                       // so many lamps are out, from the front of the list

    /** One slice of the city per tick, so nobody notices. */
    private void scan() {
        if (scanX > OUT) { if (!living) { living = true; lamps.sort(Comparator.comparingInt(l -> (l.at.getX() - cx >= 0 ? 1 : 0) + (l.at.getZ() - cz >= 0 ? 2 : 0))); residents(); } return; }
        int x = cx + scanX++;
        BlockData black = Material.BLACK_CONCRETE.createBlockData(), dim = Material.LIGHT.createBlockData("[level=6]");
        for (int z = cz - OUT; z <= cz + OUT; z++) {
            if (!w.isChunkLoaded(x >> 4, z >> 4)) continue;
            for (int y = Math.max(w.getMinHeight(), floorY - 26); y <= Math.min(w.getMaxHeight() - 1, floorY + 46); y++) {
                Material m = w.getType(x, y, z);
                if (m == Material.STRUCTURE_VOID) homes.add(new double[]{x - cx, y - floorY, z - cz});
                else if (LAMPS.contains(m)) lamps.add(new Lamp(w.getBlockAt(x, y, z), m.createBlockData(), black));
                else if (m == Material.LIGHT) { Block b = w.getBlockAt(x, y, z); lamps.add(new Lamp(b, b.getBlockData(), dim)); }
            }
        }
    }

    void power(boolean on) {
        if (dark == !on) return;
        dark = !on;
        for (Player p : w.getPlayers()) { p.playSound(p.getLocation(), on ? Sound.BLOCK_BEACON_ACTIVATE : Sound.BLOCK_BEACON_DEACTIVATE, 1f, 0.7f); p.playSound(p.getLocation(), Sound.BLOCK_LEVER_CLICK, 1f, 0.5f); }
    }

    private void lights() {
        int step = Math.max(20, lamps.size() / 15);
        for (int k = 0; k < step && dark && out < lamps.size(); k++) { Lamp l = lamps.get(out++); if (l.at.getType() == l.on.getMaterial()) l.at.setBlockData(l.off, false); }
        for (int k = 0; k < step && !dark && out > 0; k++) back(lamps.get(--out));
    }
    private void back(Lamp l) { if (l.at.getType() == l.off.getMaterial()) l.at.setBlockData(l.on, false); }
    private void lightsNow(boolean on) { dark = !on; while (out > 0) back(lamps.get(--out)); }

    // ── Midnight ──────────────────────────────────────────────────────────────

    /** One stroke of the bell. */
    void stroke(int number) {
        for (Player p : w.getPlayers()) { p.playSound(p.getLocation(), Sound.BLOCK_BELL_USE, 1.4f, 0.5f); p.playSound(p.getLocation(), Sound.BLOCK_BELL_RESONATE, 0.7f, 0.6f); }
        count(number);
    }

    // For the checks.
    int lampsNow() { return lamps.size(); }
    int outNow() { return out; }
    int homesNow() { return homes.size(); }
}
