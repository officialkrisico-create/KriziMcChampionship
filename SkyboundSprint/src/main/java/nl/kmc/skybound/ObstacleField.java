package nl.kmc.skybound;

import nl.kmc.game.api.arcade.TemporaryBlocks;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.data.BlockData;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.entity.Display;
import org.bukkit.util.Transformation;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Reads the obstacles of a course, shows them during a game and puts everything back afterwards. */
final class ObstacleField {

    static final String TAG = "kmc_sprint_obstacle";

    private final List<Obstacle> all = new ArrayList<>();
    /** The pieces an obstacle is made of, in the order of {@link #pieces}. */
    private final Map<Obstacle, List<BlockDisplay>> shown = new HashMap<>();
    private final Map<Obstacle, List<Block>> blinkBlocks = new HashMap<>();
    private final Map<Obstacle, List<BlockData>> blinkData = new HashMap<>();
    private final Map<Obstacle, Integer> blinkState = new HashMap<>();
    private final TemporaryBlocks blocks = new TemporaryBlocks();
    private final Map<Obstacle, List<Piece>> drawn = new HashMap<>();
    private final Flow flow = new Flow();
    private final java.util.Random rnd = new java.util.Random();
    private final Map<Obstacle, Material> looks = new LinkedHashMap<>(), stripes = new HashMap<>();

    /** One piece: where it hangs, its shape around that point, and whether it wears the second colour. */
    private record Piece(double x, double y, double z, Transformation shape, boolean second) { }

    /** A cube with a longer, thinner block through every side, and the same again on its edge: together almost a ball. Sizes for radius 1. */
    private static final float[][] ROUND = {{1.16f, 1.16f, 1.16f}, {1.76f, 0.68f, 0.68f}, {0.68f, 1.76f, 0.68f}, {0.68f, 0.68f, 1.76f}};
    private static final Quaternionf STRAIGHT = new Quaternionf(), ON_EDGE = new Quaternionf().rotateX((float) (Math.PI / 4)).rotateY((float) (Math.PI / 4));

    static ObstacleField load(ConfigurationSection sec, World world, List<String> problems) {
        ObstacleField f = new ObstacleField();
        if (sec == null) return f;
        for (String id : sec.getKeys(false)) {
            ConfigurationSection s = sec.getConfigurationSection(id);
            Obstacle.Type type = s == null ? null : Obstacle.Type.parse(s.getString("type"));
            if (type == null) { problems.add("obstakel " + id + " heeft geen geldig type (" + TYPES + ")"); continue; }
            Obstacle o = new Obstacle(id, type);
            o.x = s.getDouble("x"); o.y = s.getDouble("y"); o.z = s.getDouble("z");
            o.x2 = s.getDouble("x2", o.x); o.y2 = s.getDouble("y2", o.y); o.z2 = s.getDouble("z2", o.z);
            o.length = s.getDouble("length", o.length);
            o.arms = type == Obstacle.Type.SWEEPER ? s.getInt("arms", 2) == 1 ? 1 : 2 : s.getInt("arms", type == Obstacle.Type.BELT ? 0 : 4);
            o.radius = s.getDouble("radius", type == Obstacle.Type.HAMMER ? 1.4 : type == Obstacle.Type.RING ? 0.5 : type == Obstacle.Type.LOG ? 1.5 : o.radius); o.swing = s.getDouble("swing", switch (type) { case BRIDGE -> 16; case SEESAW -> 9; case RING -> 38; default -> o.swing; }); o.yaw = s.getDouble("yaw", o.yaw); o.up = s.getDouble("up", o.up);
            if (type == Obstacle.Type.HAMMER) o.length = s.getDouble("length", 8);
            if (type == Obstacle.Type.RING) { o.length = s.getDouble("length", 5); o.up = s.getDouble("up", 0.5); }
            if (type == Obstacle.Type.TRAMPOLINE) o.up = s.getDouble("up", 1.35);
            double size = type == Obstacle.Type.SLIDER || type == Obstacle.Type.PUNCH ? 1.5 : type == Obstacle.Type.BRIDGE || type == Obstacle.Type.TRAMPOLINE ? 3 : type == Obstacle.Type.SEESAW ? 7 : 0.6;
            o.width = s.getDouble("width", size); o.depth = s.getDouble("depth", size); o.height = s.getDouble("height", size);
            o.period = s.getDouble("period", 4) * 20;
            o.phase = s.getDouble("phase", 0);
            o.strength = s.getDouble("strength", switch (type) { case BELT -> 0.1; case BRIDGE, SEESAW -> 0.09; case RING, TRAMPOLINE -> 0.3; default -> 0.9; });
            o.onTicks = (int) (s.getDouble("on", type == Obstacle.Type.TRAMPOLINE ? 12 : 3) * 20); o.offTicks = (int) (s.getDouble("off", 2) * 20); o.warnTicks = (int) (s.getDouble("warn", 1) * 20);
            for (String p : o.problems()) problems.add("obstakel " + id + " " + p);
            Material m = Material.matchMaterial(s.getString("material", "RED_CONCRETE"));
            if (m == null || !m.isBlock()) { problems.add("obstakel " + id + " heeft een onbekend blok als material"); m = Material.RED_CONCRETE; }
            f.looks.put(o, m);
            Material stripe = Material.matchMaterial(s.getString("stripe", ""));
            if (stripe != null && stripe.isBlock()) f.stripes.put(o, stripe);
            f.all.add(o);
            if (type == Obstacle.Type.DOOR && o.arms >= 2 && o.arms <= 12) o.shuffle(f.rnd);
            if (type == Obstacle.Type.SEESAW) o.tilt = f.rnd.nextBoolean() ? 0.6 : -0.6;
            if (type == Obstacle.Type.BLINK && world != null) {
                List<Block> list = new ArrayList<>();
                List<BlockData> data = new ArrayList<>();
                int x1 = (int) Math.min(o.x, o.x2), y1 = (int) Math.min(o.y, o.y2), z1 = (int) Math.min(o.z, o.z2);
                int x2 = (int) Math.max(o.x, o.x2), y2 = (int) Math.max(o.y, o.y2), z2 = (int) Math.max(o.z, o.z2);
                if ((long) (x2 - x1 + 1) * (y2 - y1 + 1) * (z2 - z1 + 1) > 2000) { problems.add("obstakel " + id + " is te groot (hoogstens 2000 blokken)"); continue; }
                for (int x = x1; x <= x2; x++) for (int y = y1; y <= y2; y++) for (int z = z1; z <= z2; z++) {
                    Block b = world.getBlockAt(x, y, z);
                    if (!b.getType().isAir()) { list.add(b); data.add(b.getBlockData()); }
                }
                if (list.isEmpty()) problems.add("obstakel " + id + ": er staan geen blokken in dat gebied");
                f.blinkBlocks.put(o, list);
                f.blinkData.put(o, data);
            }
        }
        return f;
    }

    List<Obstacle> all() { return all; }

    /** Is this spot unsafe to put somebody down on? */
    String touching(Location l) {
        if (l == null) return null;
        for (Obstacle o : all) {
            if (o.everTouches(l.getX(), l.getY(), l.getZ())) return o.id;
            if (o.type == Obstacle.Type.STONE && l.getX() >= Math.min(o.x, o.x2) && l.getX() <= Math.max(o.x, o.x2) + 1 && l.getZ() >= Math.min(o.z, o.z2) && l.getZ() <= Math.max(o.z, o.z2) + 1
                    && Math.abs(l.getY() - Math.max(o.y, o.y2) - 1) < 0.5) return o.id;
            for (Block b : blinkBlocks.getOrDefault(o, List.of()))
                if (b.getX() == l.getBlockX() && b.getZ() == l.getBlockZ() && b.getY() == l.getBlockY() - 1) return o.id;
        }
        return null;
    }

    void show(World w) {
        for (BlockDisplay d : w.getEntitiesByClass(BlockDisplay.class)) if (d.getScoreboardTags().contains(TAG)) d.remove();
        flow.reset(SkyboundSprintManager.TICKS);
        for (Obstacle o : all) {
            if (o.type == Obstacle.Type.BLINK) continue;
            floor(w, o);
            List<BlockDisplay> list = new ArrayList<>();
            List<Piece> first = pieces(o, 0);
            drawn.put(o, first);
            for (Piece q : first) list.add(w.spawn(new Location(w, q.x, q.y, q.z), BlockDisplay.class, e -> {
                e.setBlock((q.second ? stripes.getOrDefault(o, looks.get(o)) : looks.get(o)).createBlockData());
                e.setTransformation(q.shape);
                e.setTeleportDuration(SkyboundSprintManager.TICKS);
                e.setBrightness(new Display.Brightness(15, 15));
                e.setViewRange(2f);
                e.setPersistent(false);
                e.addScoreboardTag(TAG);
            }));
            shown.put(o, list);
        }
    }

    /** What people really stand on: invisible blocks inside the log, the bridge and the seesaw, and behind the painted doors. */
    private void floor(World w, Obstacle o) {
        switch (o.type) {
            case LOG, BRIDGE, SEESAW -> {
                int half = o.type == Obstacle.Type.LOG ? 0 : (int) (o.width / 2), y = (int) Math.round(o.y) - 1, cx = (int) Math.floor(o.x), cz = (int) Math.floor(o.z);
                int from = (int) Math.floor(o.alongZ() ? Math.min(o.z, o.z2) : Math.min(o.x, o.x2)), to = (int) Math.ceil(o.alongZ() ? Math.max(o.z, o.z2) : Math.max(o.x, o.x2)) - 1;
                for (int i = from; i <= to; i++) for (int k = -half; k <= half; k++) blocks.set(o.alongZ() ? w.getBlockAt(cx + k, y, i) : w.getBlockAt(i, y, cz + k), Material.BARRIER);
            }
            case DOOR -> { for (int i = 0; i < o.arms; i++) { int[] d = o.door(i); for (int k = 0; k < 2; k++) for (int h = 0; h < 3; h++)
                blocks.set(w.getBlockAt(d[0] + (o.alongZ() ? 0 : k), (int) Math.floor(o.y) + h, d[1] + (o.alongZ() ? k : 0)), o.real[i] ? Material.AIR : Material.BARRIER); } }
            case STONE -> stone(w, o, true);
            default -> { }
        }
    }

    private void stone(World w, Obstacle o, boolean there) {
        for (int x = (int) Math.min(o.x, o.x2); x <= Math.max(o.x, o.x2); x++) for (int y = (int) Math.min(o.y, o.y2); y <= Math.max(o.y, o.y2); y++) for (int z = (int) Math.min(o.z, o.z2); z <= Math.max(o.z, o.z2); z++)
            blocks.set(w.getBlockAt(x, y, z), there ? Material.BARRIER : Material.AIR);
    }

    // ── What the game asks ────────────────────────────────────────────────────

    /** These go the other way when the time turns round; the rest keeps its own rhythm. */
    private static boolean turns(Obstacle o) {
        return switch (o.type) { case SWEEPER, SLIDER, HAMMER, LOG, BELT, BRIDGE, RING -> true; default -> false; };
    }

    void turnRound() { flow.turn(); }
    int way() { return flow.way(); }
    boolean canTurn() { return all.stream().anyMatch(ObstacleField::turns); }

    /** Its own time now. */
    double time(Obstacle o, long tick) { return turns(o) ? flow.now : tick; }

    Obstacle.Push hit(Obstacle o, long tick, double[] was, double[] now) {
        return turns(o) ? o.hit(flow.was, flow.now, was, now) : o.hit(tick - SkyboundSprintManager.TICKS, tick, was, now);
    }

    /** What moves somebody who stands here: {x, z} per tick, or null. */
    double[] carry(long tick, Location l) {
        for (Obstacle o : all) { double[] c = o.carry(time(o, tick), l.getX(), l.getY(), l.getZ()); if (c != null) return c; }
        return null;
    }

    /** Everybody who runs: their places decide how a seesaw tips. */
    void weigh(List<Location> people) {
        for (Obstacle o : all) {
            if (o.type != Obstacle.Type.SEESAW) continue;
            double sum = 0;
            for (Location l : people) if (o.carry(0, l.getX(), l.getY(), l.getZ()) != null) sum += o.alongZ() ? l.getX() - o.x : l.getZ() - o.z;
            o.tip(sum);
        }
    }

    /** What happened at a wall with doors: 0 nothing, 1 a door flew open, 2 he ran into a painted one. */
    int door(Obstacle o, long tick, Location l) {
        int i = o.doorAt(l.getX(), l.getY(), l.getZ());
        if (i < 0 || o.real.length <= i) return 0;
        if (o.real[i]) {
            boolean shut = o.openUntil[i] <= tick;
            o.openUntil[i] = tick + 100;
            return shut ? 1 : 0;
        }
        double past = o.past(l.getX(), l.getZ());
        if (past < -0.86 || past > 0) return 0;
        o.shakeUntil[i] = tick + 12;
        return 2;
    }

    /** Every twenty seconds other doors are real, as long as nobody is near and none is open. */
    void shuffleDoors(long tick, World w, List<Location> people) {
        for (Obstacle o : all) {
            if (o.type != Obstacle.Type.DOOR || (tick + Math.floorMod(o.id.hashCode(), 7) * 40L) % 400 != 0) continue;
            if (java.util.Arrays.stream(o.openUntil).anyMatch(t -> t > tick) || people.stream().anyMatch(l -> Math.abs(o.past(l.getX(), l.getZ())) < 2 && Math.abs(l.getY() - o.y) < 4)) continue;
            o.shuffle(rnd);
            floor(w, o);
        }
    }

    /** What an obstacle looks like at this tick; always the same number of pieces. */
    private static List<Piece> pieces(Obstacle o, double tick) {
        List<Piece> out = new ArrayList<>();
        switch (o.type) {
            case SWEEPER -> {                                                       // padding in blocks of one, by turns in both colours
                double a = o.angle(tick);
                Quaternionf turn = new Quaternionf().rotateY((float) -a);
                int n = (int) Math.ceil(o.length);
                for (int side = 0; side < o.arms; side++) for (int i = 0; i < n; i++) {
                    double part = o.length / n, from = side == 0 ? i * part : -(i + 1) * part;
                    out.add(new Piece(o.x, o.y, o.z, new Transformation(turn.transform(new Vector3f((float) from, 0, (float) (-o.width / 2))), turn,
                            new Vector3f((float) part, (float) o.height, (float) o.width), new Quaternionf()), i % 2 == 1));
                }
            }
            case SLIDER -> {
                double[] p = o.slide(tick);
                out.add(new Piece(p[0], p[1], p[2], box(-o.width / 2, 0, -o.depth / 2, o.width, o.height, o.depth), false));
            }
            case PUNCH -> {                                                         // a round glove, and an arm that reaches back into the wall
                double[] p = o.slide(tick);
                double way = Math.max(0.01, Math.hypot(o.x2 - o.x, o.z2 - o.z)), ux = (o.x2 - o.x) / way, uz = (o.z2 - o.z) / way;
                double thick = o.height * 0.4, along = Math.abs(ux) > Math.abs(uz) ? o.width : o.depth, back = along / 2 + 0.6;
                out.add(new Piece(p[0], p[1], p[2], box(-ux * back - (Math.abs(ux) * 1.2 + (1 - Math.abs(ux)) * thick) / 2, o.height / 2 - thick / 2, -uz * back - (Math.abs(uz) * 1.2 + (1 - Math.abs(uz)) * thick) / 2,
                        Math.abs(ux) * 1.2 + (1 - Math.abs(ux)) * thick, thick, Math.abs(uz) * 1.2 + (1 - Math.abs(uz)) * thick), true));
                for (int i = 0; i < 8; i++) out.add(new Piece(p[0], p[1], p[2], round(i, Math.min(o.height, along) / 2, o.height / 2), false));
            }
            case BALL -> { for (int i = 0; i < 8; i++) out.add(new Piece(o.x, o.y, o.z, round(i, o.radius, 0), false)); }
            case HAMMER -> {
                double[] p = o.ball(tick);
                Quaternionf turn = new Quaternionf().rotateY((float) Math.toRadians(o.yaw)).rotateX((float) -o.rope(tick));      // first swing along z, then turn to its direction
                float w = 0.3f, l = (float) o.length;
                out.add(new Piece(o.x, o.y, o.z, new Transformation(turn.transform(new Vector3f(-w / 2, -l, -w / 2)), turn, new Vector3f(w, l, w), new Quaternionf()), true));
                for (int i = 0; i < 8; i++) out.add(new Piece(p[0], p[1], p[2], round(i, o.radius, 0), false));
            }
            case BLINK -> { }
            case LOG -> {                                                           // four beams through each other, by turns in both colours
                double run = o.run(), r = o.radius, a = o.angle(tick), mx = (o.x + o.x2) / 2, mz = (o.z + o.z2) / 2;
                boolean along = o.alongZ();
                for (int i = 0; i < 4; i++) {
                    Quaternionf q = along ? new Quaternionf().rotateZ((float) (a + i * Math.PI / 4)) : new Quaternionf().rotateX((float) (a + i * Math.PI / 4));
                    double end = run - i * 0.02;                                    // no two ends in the same plane
                    out.add(new Piece(mx, o.y - r, mz, turned(0, 0, 0, q, along ? r * 2 : end, r * 0.83, along ? end : r * 2), i % 2 == 1));
                }
            }
            case BELT -> {
                if (Math.abs(o.y2 - o.y) > 0.5) break;                              // a slide: the ice is enough
                double w = Math.toRadians(o.yaw), sx = Math.sin(w), sz = Math.cos(w), run = o.run(), wide = Math.abs(sx) > 0.5 ? Math.abs(o.z2 - o.z) : Math.abs(o.x2 - o.x), cx = (o.x + o.x2) / 2, cz = (o.z + o.z2) / 2;
                Quaternionf q = new Quaternionf().rotateY((float) w);
                int n = (int) Math.max(1, Math.round(run / 2));
                for (int i = 0; i < n; i++) {
                    double at = i * run / n + o.strength * tick;
                    at -= Math.floor(at / run) * run;
                    double big = Math.max(0.001, Math.min(1, (Math.min(at, run - at) - 0.3) * 2));      // gone before it starts again at the other end
                    out.add(new Piece(cx + sx * (at - run / 2), o.y, cz + sz * (at - run / 2), turned(0, 0.015, 0, q, (wide - 0.4) * big, 0.05, 0.5 * big), true));
                }
                for (int i = 0; i < o.arms; i++) {
                    double[] c = o.cone(i, tick);
                    double k = Math.max(0.001, c[2]);
                    out.add(new Piece(c[0], o.y, c[1], turned(0, 0.05 * k, 0, STRAIGHT, 0.85 * k, 0.1 * k, 0.85 * k), false));
                    out.add(new Piece(c[0], o.y, c[1], turned(0, 0.3 * k, 0, STRAIGHT, 0.58 * k, 0.4 * k, 0.58 * k), false));
                    out.add(new Piece(c[0], o.y, c[1], turned(0, 0.62 * k, 0, STRAIGHT, 0.42 * k, 0.25 * k, 0.42 * k), true));
                    out.add(new Piece(c[0], o.y, c[1], turned(0, 0.95 * k, 0, STRAIGHT, 0.26 * k, 0.42 * k, 0.26 * k), false));
                }
            }
            case BRIDGE, SEESAW -> {
                boolean along = o.alongZ(), plank = o.type == Obstacle.Type.SEESAW;
                double run = o.run(), lean = Math.toRadians(o.swing) * o.low(tick), fromX = Math.min(o.x, o.x2), fromZ = Math.min(o.z, o.z2);
                Quaternionf q = along ? new Quaternionf().rotateZ((float) -lean) : new Quaternionf().rotateX((float) lean);
                int n = plank ? (int) Math.ceil(run / 4) : (int) Math.round(run);
                for (int i = 0; i < n; i++) {
                    double part = run / n, at = (i + 0.5) * part, x = along ? o.x : fromX + at, z = along ? fromZ + at : o.z, l = plank ? part : part * 0.8;
                    out.add(new Piece(x, o.y, z, turned(0, -0.13, 0, q, along ? o.width : l, 0.25, along ? l : o.width), i % 2 == 1));
                }
                if (plank) break;
                for (int side = -1; side <= 1; side += 2) for (int i = 0; i < 4; i++) {            // the ropes lean with it, and hang through in the middle
                    double part = run / 4, at = (i + 0.5) * part, x = along ? o.x : fromX + at, z = along ? fromZ + at : o.z, high = i == 0 || i == 3 ? 1.35 : 1.05, off = side * o.width / 2;
                    out.add(new Piece(x, o.y, z, turned(along ? off : 0, high, along ? 0 : off, q, along ? 0.1 : part, 0.1, along ? part : 0.1), true));
                    out.add(new Piece(x, o.y, z, turned(along ? off : 0, high / 2, along ? 0 : off, q, 0.08, high, 0.08), true));
                }
            }
            case STONE -> {
                double w = Math.abs(o.x2 - o.x) + 1, h = Math.abs(o.y2 - o.y) + 1, d = Math.abs(o.z2 - o.z) + 1, cx = (o.x + o.x2 + 1) / 2, cz = (o.z + o.z2 + 1) / 2, cy = Math.min(o.y, o.y2) + h / 2;
                double dir = Math.toRadians(o.yaw), sx = Math.sin(dir), sz = Math.cos(dir), deep = Math.abs(sx) * w + Math.abs(sz) * d;
                int state = o.state((long) tick);
                double in = state == 0 ? deep * 0.96 : 0, shake = state == 1 && ((long) tick / 2) % 2 == 0 ? 0.06 : 0;
                out.add(new Piece(cx, cy, cz, turned(sx * in + sz * shake, 0, sz * in + sx * shake, STRAIGHT, w - 0.02, h - 0.02, d - 0.02), false));
            }
            case DOOR -> {
                double dir = Math.toRadians(o.yaw);
                Quaternionf way = new Quaternionf().rotateY((float) dir);
                for (int i = 0; i < o.arms; i++) {
                    int[] d = o.door(i);
                    double cx = d[0] + (o.alongZ() ? 0.5 : 1), cz = d[1] + (o.alongZ() ? 1 : 0.5);
                    boolean open = o.openUntil.length > i && o.openUntil[i] > tick, shake = o.shakeUntil.length > i && o.shakeUntil[i] > tick && ((long) tick / 2) % 2 == 0;
                    Quaternionf q = new Quaternionf(way);
                    if (open) q.rotateX((float) (Math.PI / 2 - 0.03));                 // it falls over, away from the runner
                    for (int part = 0; part < 3; part++) {                            // the door, its panel and its knob
                        Vector3f mid = q.transform(new Vector3f(part == 2 ? 0.72f : 0, part == 2 ? 1.35f : 1.49f, shake ? 0.1f : 0));
                        double big = part == 0 ? 1.96 : part == 1 ? 1.3 : 0.18;
                        out.add(new Piece(cx, o.y, cz, turned(mid.x, mid.y + (open ? 0.1 : 0), mid.z, q, big, part == 0 ? 2.96 : part == 1 ? 2.2 : 0.18, part == 0 ? 0.2 : part == 1 ? 0.28 : 0.5), part > 0));
                    }
                }
            }
            case RING -> {
                double[] p = o.ball(tick);
                Quaternionf turn = new Quaternionf().rotateY((float) Math.toRadians(o.yaw)).rotateX((float) -o.rope(tick));
                double r = Math.max(0.35, o.radius), rope = o.length - r;
                Vector3f mid = turn.transform(new Vector3f(0, (float) (-rope / 2), 0));
                out.add(new Piece(o.x, o.y, o.z, turned(mid.x, mid.y, mid.z, turn, 0.09, rope, 0.09), true));
                for (int i = 0; i < 8; i++) {
                    Quaternionf q = new Quaternionf(turn).rotateZ((float) (i * Math.PI / 4));
                    Vector3f at = q.transform(new Vector3f(0, (float) r, 0));
                    out.add(new Piece(p[0], p[1], p[2], turned(at.x, at.y, at.z, q, r * 0.9, 0.14, 0.14), i % 2 == 1));
                }
            }
            case TRAMPOLINE -> {
                int slack = o.slack(tick);
                for (int i = 0; i < o.arms; i++) {
                    double[] m = o.mat(i);
                    boolean bad = i == slack;
                    Quaternionf q = bad ? new Quaternionf().rotateZ(0.16f).rotateX(0.1f) : STRAIGHT;
                    out.add(new Piece(m[0], o.y, m[1], turned(0, bad ? -0.55 : -0.06, 0, q, o.width - 0.5, 0.08, o.width - 0.5), false));
                    for (int k = 0; k < 4; k++) {                                       // the frame
                        double f = o.width / 2 - 0.12, s = k % 2 == 0 ? 1 : -1;
                        out.add(new Piece(m[0], o.y, m[1], k < 2 ? turned(0, -0.12, s * f, STRAIGHT, o.width, 0.24, 0.24) : turned(s * f, -0.12, 0, STRAIGHT, 0.24, 0.24, o.width - 0.48), true));
                    }
                }
            }
        }
        return out;
    }

    private static Transformation box(double x, double y, double z, double w, double h, double d) {
        return new Transformation(new Vector3f((float) x, (float) y, (float) z), new Quaternionf(), new Vector3f((float) w, (float) h, (float) d), new Quaternionf());
    }

    /** A box of this size with its middle here, turned. */
    private static Transformation turned(double x, double y, double z, Quaternionf q, double w, double h, double d) {
        return new Transformation(new Vector3f((float) x, (float) y, (float) z).sub(q.transform(new Vector3f((float) w / 2, (float) h / 2, (float) d / 2))), new Quaternionf(q), new Vector3f((float) w, (float) h, (float) d), new Quaternionf());
    }

    /** One of the eight blocks of a ball. */
    private static Transformation round(int i, double radius, double up) {
        Quaternionf turn = new Quaternionf(i < 4 ? STRAIGHT : ON_EDGE);
        Vector3f s = new Vector3f(ROUND[i % 4]).mul((float) radius);
        return new Transformation(turn.transform(new Vector3f(s).mul(-0.5f)).add(0, (float) up, 0), turn, s, new Quaternionf());
    }

    /** Moves the picture and the blinking blocks to this tick. */
    void tick(long tick) {
        if (tick > 0) flow.step(SkyboundSprintManager.TICKS);
        for (Obstacle o : all) {
            o.flow = turns(o) ? flow.way() : 1;
            if (o.type == Obstacle.Type.STONE) {
                int state = o.state(tick);
                Integer old = blinkState.put(o, state);
                List<BlockDisplay> l = shown.get(o);
                if (l != null && !l.isEmpty() && (old == null || (old == 0) != (state == 0))) stone(l.get(0).getWorld(), o, state != 0);
            }
            if (o.type == Obstacle.Type.BLINK) {
                int state = o.state(tick);
                Integer old = blinkState.put(o, state);
                if (old != null && old == state) continue;
                List<Block> list = blinkBlocks.get(o);
                if (list == null) continue;
                for (int i = 0; i < list.size(); i++) {
                    if (state == 0) blocks.set(list.get(i), Material.AIR);
                    else if (state == 1) blocks.set(list.get(i), Material.RED_STAINED_GLASS);
                    else blocks.setData(list.get(i), blinkData.get(o).get(i));
                }
                continue;
            }
            List<BlockDisplay> list = shown.get(o);
            if (list == null || o.type == Obstacle.Type.BALL) continue;
            if (o.type == Obstacle.Type.PUNCH && o.reach(tick) == 0 && o.reach(tick + SkyboundSprintManager.TICKS) == 0) continue;      // waiting in the wall
            List<Piece> now = pieces(o, turns(o) ? flow.next : tick + SkyboundSprintManager.TICKS), old = drawn.put(o, now);      // it gets there exactly on that tick
            for (int i = 0; i < list.size(); i++) {
                BlockDisplay d = list.get(i);
                Piece q = now.get(i), before = old == null ? null : old.get(i);
                if (q.equals(before) || !d.isValid()) continue;
                if (d.getX() != q.x || d.getY() != q.y || d.getZ() != q.z) d.teleport(new Location(d.getWorld(), q.x, q.y, q.z));
                if (before != null && before.shape.equals(q.shape)) continue;          // this one keeps its shape
                d.setInterpolationDelay(0);
                d.setInterpolationDuration(o.type == Obstacle.Type.DOOR || o.type == Obstacle.Type.STONE && o.state(tick) != 1 ? 6 : SkyboundSprintManager.TICKS);
                d.setTransformation(q.shape);
            }
        }
    }

    void clear() {
        shown.values().forEach(l -> l.forEach(d -> { if (d.isValid()) d.remove(); }));
        shown.clear();
        drawn.clear();
        blinkState.clear();
        blocks.restoreAll();
    }

    /** The keys that can be set with /sprint obstacle set. */
    static final List<String> KEYS = List.of("period", "phase", "length", "arms", "width", "height", "depth", "radius", "swing", "yaw", "strength", "up", "material", "stripe", "on", "off", "warn");

    static final List<String> TYPE_NAMES = java.util.Arrays.stream(Obstacle.Type.values()).map(t -> t.name().toLowerCase(Locale.ROOT)).toList();
    private static final String TYPES = String.join(", ", TYPE_NAMES);

    /** Checks and converts a value; null = not valid. */
    static Object value(String key, String raw) {
        if (key.equals("material") || key.equals("stripe")) { Material m = Material.matchMaterial(raw); return m != null && m.isBlock() ? m.name().toLowerCase(Locale.ROOT) : null; }
        try {
            double d = Double.parseDouble(raw);
            if (!Double.isFinite(d)) return null;
            return key.equals("arms") ? (Object) (int) d : (Object) d;
        } catch (NumberFormatException e) { return null; }
    }
}
