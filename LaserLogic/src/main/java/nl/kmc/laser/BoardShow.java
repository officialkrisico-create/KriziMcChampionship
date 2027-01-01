package nl.kmc.laser;

import net.kyori.adventure.text.Component;
import nl.kmc.kmccore.fx.Boxes;
import nl.kmc.laser.LaserBoard.Comp;
import nl.kmc.laser.LaserBoard.Type;
import nl.kmc.laser.PuzzleDef.View;
import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.block.data.BlockData;
import org.bukkit.block.data.Lightable;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.TextDisplay;
import org.joml.Matrix3f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.*;

/**
 * One board in the world. It lies on the floor, stands upright as a wall, or hangs as three glass floors above each other. The blocks that
 * were there come back with {@link #clear()}; beams, mirrors and walls that sink are displays.
 */
final class BoardShow {

    /** Every mirror gets its own colour each puzzle, so a hint can say "the red mirror". */
    enum MirrorColor {
        RED("§c"), ORANGE("§6"), YELLOW("§e"), LIME("§a"), CYAN("§3"), BLUE("§9"), PURPLE("§5"), PINK("§d"), WHITE("§f"), BROWN("§8");
        final String code, key = name().toLowerCase(Locale.ROOT);
        final Material block = Material.valueOf(name() + "_CONCRETE");
        MirrorColor(String code) { this.code = code; }
    }

    static final int FLOOR = 4;                                    // blocks between two floors
    private static final double CELLS_PER_TICK = 0.4;
    private static final int MAX_STICKS = 60;

    final Location origin;
    private final boolean north;                                   // a wall stands on the north side of the place and looks south
    private final Material floor, rim;
    private final Map<Block, BlockData> original = new LinkedHashMap<>();
    private final List<Entity> parts = new ArrayList<>();
    private final Map<Integer, MirrorShow> mirrors = new HashMap<>();
    private final Map<Integer, GateShow> gates = new HashMap<>();
    private final List<BlockDisplay> crystals = new ArrayList<>(), strips = new ArrayList<>();
    private final List<double[]> stripAt = new ArrayList<>(), crystalAt = new ArrayList<>();
    private final List<Stick> sticks = new ArrayList<>();
    private final Random rnd = new Random();
    Map<String, MirrorColor> colors = new HashMap<>();
    View view = View.FLAT;
    int w, h;
    private int rows;                                              // of one floor
    private Location base;                                         // the middle of cell (0, 0)
    private final Quaternionf turn = new Quaternionf();
    private final Vector3f right = new Vector3f(), down = new Vector3f(), out = new Vector3f();
    private LaserSim.Result light;
    private int longest;

    private static final class MirrorShow { BlockDisplay glass, frame; TextDisplay label; double angle; boolean slash; }
    private static final class GateShow { Block block; BlockDisplay wall; boolean open, solid = true; int x, y; }

    /** A beam from one point to another: a bright core in coloured glass, with a pulse that runs along it. */
    private final class Stick {
        final BlockDisplay core = Boxes.block(base, Material.WHITE_CONCRETE), glass = Boxes.block(base, Material.RED_STAINED_GLASS), pulse = Boxes.block(base, Material.RED_CONCRETE);
        String color = "";
        Vector3f a = new Vector3f(), b = new Vector3f();
        Quaternionf q = new Quaternionf();
        double dist, len;
        boolean on, spark;
        int pulseUntil = -1;

        void set(Vector3f a, Vector3f b, String color, double dist, boolean spark) {
            this.spark = spark;
            if (on && a.equals(this.a) && b.equals(this.b) && color.equals(this.color)) return;
            if (pulseUntil >= 0) { Boxes.hide(pulse); pulseUntil = -1; }
            Vector3f d = new Vector3f(b).sub(a);
            this.a = a; this.b = b; this.dist = dist; len = d.length(); on = len > 0.01;
            if (!on) { hide(); return; }
            q = new Quaternionf().rotationTo(new Vector3f(1, 0, 0), new Vector3f(d).normalize());
            if (!color.equals(this.color)) { this.color = color; glass.setBlock(glassOf(color).createBlockData()); pulse.setBlock(coreOf(color).createBlockData()); }
            draw(1);
        }

        void draw(double thick) {
            if (!on) return;
            double x = (a.x + b.x) / 2, y = (a.y + b.y) / 2, z = (a.z + b.z) / 2;
            Boxes.put(core, x, y, z, q, len, 0.13 * thick, 0.13 * thick, 2);
            Boxes.put(glass, x, y, z, q, len + 0.02, 0.34 * thick, 0.34 * thick, 2);
        }

        void hide() { on = false; Boxes.hide(core); Boxes.hide(glass); Boxes.hide(pulse); pulseUntil = -1; }
        void remove() { core.remove(); glass.remove(); pulse.remove(); }

        /** {@code head}: how far the pulse that left the emitter is now, in cells. */
        void pulse(double head, int now) {
            if (!on) return;
            double at = head - dist;
            if (pulseUntil < 0 && at >= 0 && at < len) { Boxes.put(pulse, a.x, a.y, a.z, q, 0.5, 0.5, 0.5, 0); pulseUntil = now + 2 + (int) Math.ceil(len / CELLS_PER_TICK); return; }
            if (pulseUntil < 0) return;
            int left = pulseUntil - now;
            if (left == (int) Math.ceil(len / CELLS_PER_TICK)) Boxes.put(pulse, b.x, b.y, b.z, q, 0.5, 0.5, 0.5, left);
            else if (left <= 0) { Boxes.hide(pulse); pulseUntil = -1; }
        }
    }

    BoardShow(Location origin, boolean north, Material floor, Material rim) { this.origin = origin; this.north = north; this.floor = floor; this.rim = rim; }

    static Material glassOf(String c) {
        return switch (c) { case "RED" -> Material.RED_STAINED_GLASS; case "GREEN" -> Material.LIME_STAINED_GLASS; case "BLUE" -> Material.LIGHT_BLUE_STAINED_GLASS; case "YELLOW" -> Material.YELLOW_STAINED_GLASS;
            case "PURPLE", "MAGENTA" -> Material.MAGENTA_STAINED_GLASS; case "ORANGE" -> Material.ORANGE_STAINED_GLASS; case "CYAN" -> Material.CYAN_STAINED_GLASS; default -> Material.WHITE_STAINED_GLASS; };
    }
    private static Material coreOf(String c) { return Material.valueOf(glassOf(c).name().replace("STAINED_GLASS", "CONCRETE")); }

    // ── Where things are ──────────────────────────────────────────────────────

    private void frame(LaserBoard b, View v) {
        view = v; w = b.width(); h = b.height();
        rows = v == View.FLOORS ? PuzzleDef.floorRows(h) : h;
        right.set(1, 0, 0);
        if (v == View.WALL) {
            right.set(north ? 1 : -1, 0, 0); down.set(0, -1, 0); out.set(0, 0, north ? 1 : -1);
            int left = origin.getBlockX() + 4 - w / 2;
            base = new Location(origin.getWorld(), (north ? left : left + w - 1) + 0.5, origin.getBlockY() + h + 0.5, origin.getBlockZ() + (north ? -2 : 10) + 0.5);
        } else { down.set(0, 0, 1); out.set(0, 1, 0); base = new Location(origin.getWorld(), origin.getBlockX() + 0.5, origin.getBlockY() + 0.5, origin.getBlockZ() + 0.5); }
        new Matrix3f(right, out, down).getUnnormalizedRotation(turn);
    }

    /** The middle of a cell (or of a point between cells), seen from the middle of cell (0, 0). */
    private Vector3f off(double x, double y) {
        if (view != View.FLOORS) return new Vector3f(right).mul((float) x).add(new Vector3f(down).mul((float) y));
        int f = floorOf((int) Math.round(y));
        return new Vector3f((float) x, f * FLOOR, (float) (y - f * (rows + 1)));
    }

    private int floorOf(int y) { return Math.min(2, y / (rows + 1)); }
    private boolean between(int y) { return view == View.FLOORS && y % (rows + 1) == rows; }

    Location at(double x, double y) { Vector3f o = off(x, y); return base.clone().add(o.x, o.y, o.z); }
    Block block(int x, int y) { return at(x, y).getBlock(); }
    /** A little in front of a cell. */
    Location front(int x, int y, double far) { return at(x, y).add(out.x * far, out.y * far, out.z * far); }
    Location middle() { return view == View.FLOORS ? base.clone().add(w / 2.0, FLOOR, rows / 2.0) : at((w - 1) / 2.0, (h - 1) / 2.0); }

    /** The cell this person stands in, as {@code y * width + x}, or -1. Whoever jumps lets the light through. */
    int standsIn(Location l) {
        if (view == View.WALL || base == null || l.getWorld() != base.getWorld()) return -1;
        int x = (int) Math.floor(l.getX() - base.getX() + 0.5), z = (int) Math.floor(l.getZ() - base.getZ() + 0.5);
        double up = l.getY() - base.getY() + 0.5;
        int f = view == View.FLOORS ? (int) Math.round(up / FLOOR) : 0;
        if (x < 0 || x >= w || z < 0 || z >= rows || f < 0 || f > 2 || Math.abs(up - f * FLOOR) > 0.45) return -1;
        return (f * (rows + 1) + z) * w + x;
    }

    /** The floor (0 to 2) whose lift this person stands on, or -1. */
    int lift(Location l) {
        if (view != View.FLOORS || l.getWorld() != base.getWorld()) return -1;
        double up = l.getY() - base.getY() + 0.5;
        int f = (int) Math.round(up / FLOOR);
        return f >= 0 && f <= 2 && Math.abs(up - f * FLOOR) < 1.4 && Math.abs(l.getX() - base.getX() + 2) <= 1.1 && Math.abs(l.getZ() - base.getZ() - rows / 2) <= 1.6 ? f : -1;
    }

    // ── Drawing ───────────────────────────────────────────────────────────────

    private void put(Block b, Material m) { original.putIfAbsent(b, b.getBlockData()); b.setType(m, false); }
    private Block behind(int x, int y) { return at(x, y).subtract(out.x, out.y, out.z).getBlock(); }

    void clear() {
        parts.forEach(Entity::remove);
        parts.clear();
        sticks.forEach(Stick::remove);
        sticks.clear();
        mirrors.clear(); gates.clear(); crystals.clear(); strips.clear(); stripAt.clear(); crystalAt.clear();
        original.forEach((b, d) -> b.setBlockData(d, false));
        original.clear();
        light = null;
    }

    void render(LaserBoard b, View v) {
        clear();
        frame(b, v);
        for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) {
            if (between(y)) continue;
            Block cell = block(x, y);
            put(behind(x, y), v == View.FLOORS && floorOf(y) > 0 ? Material.GLASS : v == View.WALL ? (x + y & 1) == 0 ? Material.BLACK_CONCRETE : Material.GRAY_CONCRETE : floor);
            if (v != View.WALL) for (int up = 1; up < (v == View.FLOORS ? 3 : 2); up++) put(cell.getRelative(0, up, 0), Material.AIR);
            component(x, y, b.get(x, y), cell);
        }
        if (v == View.WALL) for (int x = -1; x <= w; x++) for (int y = -1; y <= h; y++) if (x < 0 || y < 0 || x == w || y == h) put(behind(x, y), rim);
        if (v == View.FLOORS) {
            for (int f = 0; f < 3; f++) for (int x = -3; x <= -1; x++) for (int z = -1; z <= 1; z++) {
                Block b0 = base.clone().add(x, f * FLOOR, rows / 2 + z).getBlock();
                put(b0.getRelative(0, -1, 0), x == -2 && z == 0 ? Material.SEA_LANTERN : rim);
                for (int up = 0; up < 3; up++) put(b0.getRelative(0, up, 0), Material.AIR);
            }
            for (int f = 0; f < 3; f++) label(base.clone().add(-2, f * FLOOR + 1.9, rows / 2), (f < 2 ? "§a§l⬆" : "") + (f > 0 ? "§c§l⬇" : ""));
        }
        // the strips that glow red when a turn goes wrong
        double left = -0.9, wide = w - 1 + 0.9, top = -0.9, low = rows - 1 + 0.9;
        for (double[] s : new double[][]{{(left + wide) / 2, top, w + 1, 0.3}, {(left + wide) / 2, low, w + 1, 0.3}, {left, (top + low) / 2, 0.3, rows + 1}, {wide, (top + low) / 2, 0.3, rows + 1}}) {
            strips.add(box(Material.REDSTONE_BLOCK)); stripAt.add(s);
        }
    }

    private BlockDisplay box(Material m) { BlockDisplay d = Boxes.block(base, m); parts.add(d); return d; }

    private void component(int x, int y, Comp c, Block cell) {
        Type t = c == null ? Type.EMPTY : c.type;
        Vector3f o = off(x, y);
        switch (t) {
            case EMPTY -> put(cell, Material.AIR);
            case WALL -> put(cell, Material.DEEPSLATE_BRICKS);
            case ABSORBER -> { put(cell, Material.MAGMA_BLOCK); label(front(x, y, 0.95), "§4§l✖"); }
            case SPLITTER -> put(cell, Material.PRISMARINE_BRICKS);
            case EMITTER -> { put(cell, Material.SEA_LANTERN); label(front(x, y, 0.95), "§c§l" + arrow(c.dir)); }
            case FILTER -> put(cell, Material.valueOf(glassOf(c.color).name()));
            case MIXER -> { put(cell, Material.AMETHYST_BLOCK); label(front(x, y, 0.95), "§d§l⊕" + arrow(c.dir)); }
            case TELEPORTER -> { put(cell, Material.CRYING_OBSIDIAN); label(front(x, y, 0.95), "§5§l◈ §7" + (c.pair == null ? "" : c.pair.toUpperCase(Locale.ROOT))); }
            case RECEIVER -> {
                put(cell, Material.REDSTONE_LAMP);
                label(front(x, y, 0.95), "§e§l◎");
                if (c.needColor != null) Boxes.put(box(coreOf(c.needColor)), o.x, o.y, o.z, turn, 1.06, 0.3, 1.06, 0);          // the band tells which colour it wants
            }
            case PRISM -> { put(cell, Material.BARRIER); crystals.add(box(Material.WHITE_STAINED_GLASS)); crystals.add(box(Material.SEA_LANTERN)); crystalAt.add(new double[]{o.x, o.y, o.z}); }
            case GATE -> {
                GateShow g = new GateShow();
                g.block = cell; g.x = x; g.y = y; g.wall = box(Material.IRON_BLOCK);
                put(cell, Material.BARRIER);
                Boxes.put(g.wall, o.x, o.y, o.z, turn, 0.96, 0.98, 0.96, 0);
                label(front(x, y, 0.95), "§7§l⛨ §e" + c.unlockedBy);
                gates.put(y * w + x, g);
            }
            case MIRROR -> {
                MirrorColor mc = c.rotatable ? colors.get(x + "," + y) : null;
                MirrorShow m = new MirrorShow();
                put(cell, Material.BARRIER);
                m.glass = box(Material.LIGHT_BLUE_STAINED_GLASS);
                m.frame = box(mc != null ? mc.block : Material.GRAY_CONCRETE);
                m.label = label(front(x, y, 0.85), mirrorText(c, mc));
                m.slash = c.slash; m.angle = c.slash ? 45 : -45;
                mirrors.put(y * w + x, m);
                draw(m, x, y, 0);
            }
        }
    }

    private void draw(MirrorShow m, int x, int y, int ticks) {
        Vector3f o = off(x, y);
        Quaternionf q = new Quaternionf(turn).rotateY((float) Math.toRadians(m.angle));
        Boxes.put(m.glass, o.x, o.y, o.z, q, 1.1, 0.8, 0.16, ticks);
        Vector3f low = new Vector3f(out).mul(-0.38f);
        Boxes.put(m.frame, o.x + low.x, o.y + low.y, o.z + low.z, q, 1.2, 0.2, 0.34, ticks);
    }

    private TextDisplay label(Location l, String text) {
        TextDisplay d = l.getWorld().spawn(l, TextDisplay.class, t -> {
            t.setBillboard(Display.Billboard.CENTER);
            t.setPersistent(false);
            t.addScoreboardTag(Boxes.TAG);
            t.setBackgroundColor(Color.fromARGB(0, 0, 0, 0));
            t.text(net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer.legacySection().deserialize(text));
        });
        parts.add(d);
        return d;
    }

    private static String arrow(LaserBoard.Dir d) { return switch (d) { case N -> "↑"; case E -> "→"; case S -> "↓"; case W -> "←"; }; }
    static String mirrorText(Comp c, MirrorColor mc) { return (c.unlockedBy != null ? "§8🔒 §e" + c.unlockedBy + " " : "") + (c.rotatable ? (mc != null ? mc.code : "§b") + "§l" : "§7§l") + (c.slash ? "╱" : "╲"); }

    // ── Changes ───────────────────────────────────────────────────────────────

    /** The mirror swings to how it stands now. */
    void mirror(int x, int y, Comp c) {
        MirrorShow m = mirrors.get(y * w + x);
        if (m == null || m.slash == c.slash) return;
        m.slash = c.slash;
        m.angle += 90;
        m.label.text(net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer.legacySection().deserialize(mirrorText(c, colors.get(x + "," + y))));
        draw(m, x, y, 5);
    }

    /** Lights up the mirrors somebody points at ({@code y * width + x}). */
    void aimed(Set<Integer> cells) { mirrors.forEach((k, m) -> { boolean on = cells.contains(k); if (m.frame.isGlowing() != on) { m.frame.setGlowing(on); m.glass.setGlowing(on); } }); }

    /** Shows this light: beams, lamps and the walls that sink. */
    void light(LaserBoard b, LaserSim.Result r) {
        light = r;
        int n = 0;
        longest = 0;
        for (LaserSim.Run run : r.runs) {
            if (n >= MAX_STICKS) break;
            stick(n++).set(off(run.x, run.y), straight(run), run.color, run.dist,
                    run.end == LaserSim.End.WALL || run.end == LaserSim.End.ABSORBER || run.end == LaserSim.End.BODY);
            longest = Math.max(longest, run.dist + (int) run.len + 1);
        }
        if (view == View.FLOORS) for (int i = 0; i < r.jumps.size() && n < MAX_STICKS; i++) {                     // the light climbs from floor to floor
            int[] j = r.jumps.get(i);
            stick(n++).set(off(j[0], j[1]), off(j[2], j[3]), r.jumpColors.get(i), 0, false);
        }
        for (; n < sticks.size(); n++) sticks.get(n).hide();
        for (int[] p : b.find(Type.RECEIVER)) lamp(block(p[0], p[1]), r.isActive(b.get(p[0], p[1]).id));
        gates.forEach((k, g) -> {
            boolean open = r.isActive(b.get(g.x, g.y).unlockedBy);
            if (open == g.open) return;
            g.open = open;
            Vector3f o = off(g.x, g.y), d = new Vector3f(out).mul(open ? -0.94f : 0);
            Boxes.put(g.wall, o.x + d.x, o.y + d.y, o.z + d.z, turn, 0.96, open ? 0.9 : 0.98, 0.96, 12);
            base.getWorld().playSound(g.block.getLocation(), open ? Sound.BLOCK_PISTON_CONTRACT : Sound.BLOCK_PISTON_EXTEND, 1f, 0.6f);
        });
    }

    /** The end of a run on its own floor: {@link #off} would round a point past the edge to another floor. */
    private Vector3f straight(LaserSim.Run r) {
        Vector3f a = off(r.x, r.y);
        return view == View.FLOORS ? a.add((float) (r.dir.dx * r.len), 0, (float) (r.dir.dy * r.len)) : a.add(new Vector3f(right).mul((float) (r.dir.dx * r.len))).add(new Vector3f(down).mul((float) (r.dir.dy * r.len)));
    }

    private Stick stick(int i) { while (sticks.size() <= i) sticks.add(new Stick()); return sticks.get(i); }
    private static void lamp(Block b, boolean on) { if (b.getBlockData() instanceof Lightable l && l.isLit() != on) { l.setLit(on); b.setBlockData(l, false); } }

    /** The beams go out or come back, and get thin or thick: {@code 0} is out. */
    void flicker(double thick) { for (Stick s : sticks) if (s.on) s.draw(Math.max(0.01, thick)); }

    /** 0 to 1: how red the strips around the board are. */
    void alarm(double k, int ticks) {
        for (int i = 0; i < strips.size(); i++) {
            double[] s = stripAt.get(i);
            if (k <= 0) { Boxes.hide(strips.get(i)); continue; }
            Vector3f o = view == View.FLOORS ? new Vector3f((float) s[0], 0, (float) s[1]) : off(s[0], s[1]);
            Boxes.put(strips.get(i), o.x, o.y, o.z, turn, s[2], 0.9 * k, s[3], ticks);
        }
    }

    /** Every two ticks: pulses, smoke, sparks, turning crystals, and gates nobody stands in any more. */
    void tick(int now, Set<Integer> bodies) {
        if (light == null) return;
        int round = Math.max(40, (int) (longest / CELLS_PER_TICK) + 16);
        double head = now % round * CELLS_PER_TICK;
        for (Stick s : sticks) s.pulse(head, now);
        World wd = base.getWorld();
        if (now % 6 == 0) for (Stick s : sticks) if (s.on && s.spark) wd.spawnParticle(Particle.ELECTRIC_SPARK, base.clone().add(s.b.x, s.b.y, s.b.z), 4, 0.08, 0.08, 0.08, 0.12);
        if (now % 16 == 0) for (Stick s : sticks) if (s.on && rnd.nextInt(3) == 0) {                            // smoke drifts through the light
            double k = rnd.nextDouble();
            wd.spawnParticle(Particle.CAMPFIRE_COSY_SMOKE, base.clone().add(s.a.x + (s.b.x - s.a.x) * k, s.a.y + (s.b.y - s.a.y) * k, s.a.z + (s.b.z - s.a.z) * k), 0, rnd.nextDouble() - 0.5, 0.4, rnd.nextDouble() - 0.5, 0.01);
        }
        if (now % 20 == 0) for (int i = 0; i < crystals.size(); i += 2) {
            double[] p = crystalAt.get(i / 2);
            float a = now / 20f * 0.6f;
            Boxes.put(crystals.get(i), p[0], p[1], p[2], new Quaternionf(turn).rotateY(a).rotateX(0.62f).rotateZ(0.78f), 0.85, 0.85, 0.85, 20);
            Boxes.put(crystals.get(i + 1), p[0], p[1], p[2], new Quaternionf(turn).rotateY(-a), 0.4, 0.4, 0.4, 20);
        }
        gates.forEach((k, g) -> {
            boolean solid = !g.open && !bodies.contains(k);
            if (solid == g.solid) return;
            g.solid = solid;
            g.block.setType(solid ? Material.BARRIER : Material.AIR, false);
        });
    }

    /** How many displays this board has. */
    int displays() { return parts.size() + sticks.size() * 3; }
}
