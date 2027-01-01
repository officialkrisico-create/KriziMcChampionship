package nl.kmc.laser;

import nl.kmc.laser.LaserBoard.Comp;
import nl.kmc.laser.LaserBoard.Dir;
import nl.kmc.laser.LaserBoard.Type;

import java.util.*;

/**
 * Generates a puzzle by building its solution first: a beam path with a given number of turns from the left
 * edge to a receiver. Only then are the mirrors scrambled and decoy walls added, and the result is accepted
 * only when the simulation confirms "solved with the solution, not solved as given". So a generated puzzle
 * always has a valid solution.
 */
public final class PuzzleGenerator {

    private PuzzleGenerator() { }

    /** @return a validated puzzle, or null when no layout was found in a reasonable number of tries. */
    public static PuzzleDef generate(String id, PuzzleDef.Difficulty diff, int width, int height, int turns,
                                     int points, int seconds, Random rnd) {
        for (int attempt = 0; attempt < 80; attempt++) {
            LaserBoard b = new LaserBoard(width, height);
            List<int[]> mirrors = new ArrayList<>();
            boolean[] solutionSlash = new boolean[Math.max(1, turns)];
            if (!buildPath(b, turns, rnd, mirrors, solutionSlash)) continue;

            // decoys: walls on cells the solution path does not touch (the solved board proves they are harmless)
            LaserBoard solved = b.copy();
            LaserSim.Result sr = LaserSim.trace(solved, PuzzleDef.MAX_STEPS);
            if (!LaserSim.solved(solved, sr)) continue;
            Set<String> onPath = new HashSet<>();
            for (LaserSim.Seg s : sr.segments) onPath.add(s.x() + "," + s.y());
            List<Boolean> right = new ArrayList<>();
            for (int i = 0; i < mirrors.size(); i++) right.add(solutionSlash[i]);
            traps(b, onPath, mirrors, right, rnd, 0.35);
            int walls = 2 + turns;
            for (int i = 0, tries = 0; i < walls && tries < 40; tries++) {
                int x = rnd.nextInt(width), y = rnd.nextInt(height);
                if (b.get(x, y) != null || onPath.contains(x + "," + y)) continue;
                Comp w = new Comp();
                w.type = Type.WALL;
                b.set(x, y, w);
                i++;
            }
            // more decoys: absorbers off the path, which only matter to a team that turns a mirror wrongly
            for (int i = 0, tries = 0; i < turns / 2 && tries < 40; tries++) {
                int x = rnd.nextInt(width), y = rnd.nextInt(height);
                if (b.get(x, y) != null || onPath.contains(x + "," + y)) continue;
                Comp a = new Comp();
                a.type = Type.ABSORBER;
                b.set(x, y, a);
                i++;
            }
            // scramble: every mirror turned at random, and at least half of them wrong (so it takes real turning)
            for (int[] m : mirrors) b.get(m[0], m[1]).slash = rnd.nextBoolean();
            int need = (mirrors.size() + 1) / 2;
            for (int guard = 0; guard < 50 && wrong(b, mirrors, solutionSlash) < need; guard++) {
                int[] m = mirrors.get(rnd.nextInt(mirrors.size()));
                Comp mc = b.get(m[0], m[1]);
                if (mc.slash == solutionOf(mirrors, solutionSlash, m)) mc.slash = !mc.slash;
            }
            if (LaserSim.solved(b, PuzzleDef.MAX_STEPS)) {
                int[] m = mirrors.get(rnd.nextInt(mirrors.size()));
                b.get(m[0], m[1]).slash = !b.get(m[0], m[1]).slash;
            }

            PuzzleDef def = new PuzzleDef(id, diff, b, points, seconds);
            if (def.validate().isEmpty()) return def;
        }
        return null;
    }


    /**
     * An EXPERT puzzle for a team of four: {@code lanes} independent beams (every one its own colour, from its own emitter on
     * the left edge to its own receiver that only takes that colour), {@code turnsPerLane} mirrors each, many decoy walls and
     * absorbers, and every lane after the first has a first mirror that stays locked until the receiver of the lane before it
     * is lit (so the team has to work in order, and at the same time). The solution is built first and the result is only
     * accepted when the simulation confirms it (at most 16 mirrors, so the brute-force solver can check it).
     *
     * @return a validated puzzle, or null when no layout was found in a reasonable number of tries
     */
    public static PuzzleDef generateExpert(String id, int width, int height, int lanes, int turnsPerLane,
                                           int points, int seconds, Random rnd) {
        lanes = Math.max(2, Math.min(4, lanes));
        turnsPerLane = Math.max(1, Math.min(16 / lanes, turnsPerLane));
        final String[] colors = {"RED", "BLUE", "GREEN", "YELLOW"};
        for (int attempt = 0; attempt < 1500; attempt++) {
            LaserBoard b = new LaserBoard(width, height);
            Set<String> used = new HashSet<>();
            List<int[]> mirrors = new ArrayList<>();
            List<Boolean> solution = new ArrayList<>();
            List<String> firstMirror = new ArrayList<>();          // key "x,y" of the first mirror of every lane
            boolean ok = true;
            int band = Math.max(2, (height - 2) / lanes);
            for (int k = 0; k < lanes && ok; k++) {
                int y = 1 + k * band + rnd.nextInt(Math.max(1, band - 1));
                if (y >= height - 1 || used.contains("0," + y)) { ok = false; break; }
                int before = mirrors.size();
                ok = buildLane(b, y, turnsPerLane, rnd, used, mirrors, solution, "m" + (k + 1) + "_", "r" + (k + 1), colors[k]);
                if (ok && mirrors.size() > before) firstMirror.add(mirrors.get(before)[0] + "," + mirrors.get(before)[1]);
            }
            if (!ok || mirrors.size() < lanes * 2) continue;
            LaserSim.Result sr = LaserSim.trace(b.copy(), PuzzleDef.MAX_STEPS);
            if (!LaserSim.solved(b.copy(), sr)) continue;           // the planned paths must really light every receiver
            Set<String> onPath = new HashSet<>();
            for (LaserSim.Seg s : sr.segments) onPath.add(s.x() + "," + s.y());

            traps(b, onPath, mirrors, solution, rnd, 0.5);
            // decoys: walls and absorbers on cells the solution never touches
            int walls = 6 + lanes * turnsPerLane, absorbers = 3 + lanes;
            for (int i = 0, tries = 0; i < walls + absorbers && tries < 200; tries++) {
                int x = rnd.nextInt(width), y = rnd.nextInt(height);
                if (b.get(x, y) != null || onPath.contains(x + "," + y)) continue;
                Comp c = new Comp();
                c.type = i < walls ? Type.WALL : Type.ABSORBER;
                b.set(x, y, c);
                i++;
            }
            // scramble: random orientations, at least two thirds of the mirrors wrong
            for (int[] m : mirrors) b.get(m[0], m[1]).slash = rnd.nextBoolean();
            int need = (mirrors.size() * 2 + 2) / 3;
            for (int guard = 0; guard < 200 && wrongCount(b, mirrors, solution) < need; guard++) {
                int i = rnd.nextInt(mirrors.size());
                Comp mc = b.get(mirrors.get(i)[0], mirrors.get(i)[1]);
                if (mc.slash == solution.get(i)) mc.slash = !mc.slash;
            }
            // the first mirror of lane k+1 is locked until the receiver of lane k is lit
            for (int k = 1; k < firstMirror.size(); k++) {
                String[] xy = firstMirror.get(k).split(",");
                Comp lock = b.get(Integer.parseInt(xy[0]), Integer.parseInt(xy[1]));
                if (k % 2 == 1 || !gate(b, sr, colors[k], "r" + k)) lock.unlockedBy = "r" + k;       // every second lane waits behind a wall that sinks
            }
            PuzzleDef def = new PuzzleDef(id, PuzzleDef.Difficulty.EXPERT, b, points, seconds);
            if (def.validate().isEmpty()) return def;
        }
        return null;
    }

    /** Puts an absorber on the way the beam takes when a mirror stands wrong: a wrong turn has to hurt. */
    private static void traps(LaserBoard b, Set<String> onPath, List<int[]> mirrors, List<Boolean> solution, Random rnd, double chance) {
        LaserBoard solved = b.copy();
        for (int i = 0; i < mirrors.size(); i++) solved.get(mirrors.get(i)[0], mirrors.get(i)[1]).slash = solution.get(i);
        for (int i = 0; i < mirrors.size(); i++) {
            if (rnd.nextDouble() > chance) continue;
            Comp m = solved.get(mirrors.get(i)[0], mirrors.get(i)[1]);
            m.slash = !m.slash;
            LaserSim.Result r = LaserSim.trace(solved, PuzzleDef.MAX_STEPS);
            m.slash = !m.slash;
            for (LaserSim.Run run : r.runs) {
                if (run.x != mirrors.get(i)[0] || run.y != mirrors.get(i)[1]) continue;
                for (int k = 2; k < run.len; k++) {
                    int x = run.x + run.dir.dx * k, y = run.y + run.dir.dy * k;
                    if (b.get(x, y) != null || onPath.contains(x + "," + y)) continue;
                    Comp c = new Comp();
                    c.type = Type.ABSORBER;
                    b.set(x, y, c);
                    solved.set(x, y, c);
                    break;
                }
            }
        }
    }

    /** Puts a wall that sinks on an open stretch of the beam of this colour. */
    private static boolean gate(LaserBoard b, LaserSim.Result solved, String color, String unlockedBy) {
        for (LaserSim.Run run : solved.runs) {
            if (!run.color.equals(color) || run.len < 2) continue;
            for (int k = 1; k < run.len; k++) {
                int x = run.x + run.dir.dx * k, y = run.y + run.dir.dy * k;
                if (b.get(x, y) != null || solved.segments.stream().filter(s -> s.x() == x && s.y() == y).count() != 1) continue;
                Comp c = new Comp();
                c.type = Type.GATE;
                c.unlockedBy = unlockedBy;
                b.set(x, y, c);
                return true;
            }
        }
        return false;
    }

    // ── A prism, and three floors ─────────────────────────────────────────────

    /** A board while it is being built: the cells the solution uses, and its mirrors with the way they have to stand. */
    private static final class Build {
        final LaserBoard b;
        final Set<String> used = new HashSet<>();
        final List<int[]> mirrors = new ArrayList<>();
        final List<Boolean> solution = new ArrayList<>();
        int x, y;
        Dir dir = Dir.E;
        Build(int w, int h) { b = new LaserBoard(w, h); }

        void put(int x, int y, Comp c) { b.set(x, y, c); used.add(x + "," + y); }

        Comp comp(Type t, String id, String color) { Comp c = new Comp(); c.type = t; c.id = id; if (color != null) c.color = color; return c; }

        /** Free cells straight ahead. */
        int room() {
            int n = 0;
            for (int cx = x + dir.dx, cy = y + dir.dy; b.inside(cx, cy) && !used.contains(cx + "," + cy); cx += dir.dx, cy += dir.dy) n++;
            return n;
        }

        void go(int len) { for (int i = 0; i < len; i++) { x += dir.dx; y += dir.dy; used.add(x + "," + y); } }

        /** Goes on with this many turns; every turn is a mirror. */
        boolean turns(int n, Random rnd) {
            for (int i = 0; i < n; i++) {
                int room = room();
                if (room < 2) return false;
                go(2 + rnd.nextInt(room - 1));
                Dir out = rnd.nextBoolean() ? dir.left() : dir.right();
                Comp m = comp(Type.MIRROR, "m" + (mirrors.size() + 1), null);
                m.slash = dir.reflect(true) == out;
                put(x, y, m);
                mirrors.add(new int[]{x, y});
                solution.add(m.slash);
                dir = out;
            }
            return true;
        }

        boolean receiver(String id, String color, Random rnd) {
            int room = room();
            if (room < 1) return false;
            go(1 + rnd.nextInt(room));
            Comp r = comp(Type.RECEIVER, id, null);
            r.needColor = color;
            put(x, y, r);
            return true;
        }

        /** Traps, walls and absorbers around the solution, and the mirrors turned away from it; null when it does not work out. */
        PuzzleDef finish(String id, PuzzleDef.Difficulty diff, int walls, int points, int seconds, PuzzleDef.View view, Random rnd) {
            LaserSim.Result sr = LaserSim.trace(b, PuzzleDef.MAX_STEPS);
            if (!LaserSim.solved(b, sr)) return null;
            traps(b, used, mirrors, solution, rnd, 0.6);
            for (int i = 0, tries = 0; i < walls && tries < 120; tries++) {
                int cx = rnd.nextInt(b.width()), cy = rnd.nextInt(b.height());
                if (b.get(cx, cy) != null || used.contains(cx + "," + cy)) continue;
                b.set(cx, cy, comp(Type.WALL, null, null));
                i++;
            }
            int need = (mirrors.size() * 2 + 2) / 3;
            List<Integer> order = new ArrayList<>();
            for (int i = 0; i < mirrors.size(); i++) order.add(i);
            Collections.shuffle(order, rnd);
            for (int i = 0; i < order.size(); i++) if (i < need || rnd.nextBoolean()) { Comp m = b.get(mirrors.get(order.get(i))[0], mirrors.get(order.get(i))[1]); m.slash = !m.slash; }
            PuzzleDef def = new PuzzleDef(id, diff, b, points, seconds, view);
            return def.validate().isEmpty() ? def : null;
        }
    }

    /** White light that a prism splits in red, green and blue; every colour has {@code turns} mirrors on its way to its own receiver. */
    public static PuzzleDef generatePrism(String id, PuzzleDef.Difficulty diff, int width, int height, int turns, int points, int seconds, Random rnd) {
        for (int attempt = 0; attempt < 400; attempt++) {
            Build g = new Build(width, height);
            int py = height / 2, px = 2 + rnd.nextInt(3);
            Comp em = g.comp(Type.EMITTER, null, "WHITE");
            g.put(0, py, em);
            for (int x = 1; x < px; x++) g.used.add(x + "," + py);
            g.put(px, py, g.comp(Type.PRISM, null, null));
            boolean ok = true;
            String[] color = {"RED", "GREEN", "BLUE"};
            Dir[] out = {Dir.N, Dir.E, Dir.S};
            for (int i = 0; i < 3 && ok; i++) {
                g.x = px; g.y = py; g.dir = out[i];
                ok = g.turns(turns, rnd) && g.receiver("r" + (i + 1), color[i], rnd);
            }
            PuzzleDef def = ok ? g.finish(id, diff, 3 + turns, points, seconds, PuzzleDef.View.AUTO, rnd) : null;
            if (def != null) return def;
        }
        return null;
    }

    /** One beam that climbs over three floors of {@code width} x {@code rows}: through a teleporter it comes out at the same spot one floor higher. */
    public static PuzzleDef generateFloors(String id, PuzzleDef.Difficulty diff, int width, int rows, int turns, int points, int seconds, Random rnd) {
        for (int attempt = 0; attempt < 400; attempt++) {
            Build g = new Build(width, rows * 3 + 2);
            PuzzleDef.separate(g.b);
            for (int f = 1; f <= 2; f++) for (int x = 0; x < width; x++) g.used.add(x + "," + (f * (rows + 1) - 1));
            g.y = 1 + rnd.nextInt(rows - 2);
            g.put(0, g.y, g.comp(Type.EMITTER, null, new String[]{"RED", "GREEN", "BLUE", "YELLOW"}[rnd.nextInt(4)]));
            boolean ok = true;
            for (int f = 0; f < 3 && ok; f++) {
                ok = g.turns(turns, rnd);
                if (!ok || f == 2) break;
                int room = g.room();
                if (room < 1) { ok = false; break; }
                g.go(1 + rnd.nextInt(room));
                for (int k = 0; k < 2; k++) { Comp t = g.comp(Type.TELEPORTER, null, null); t.pair = "abc".substring(f, f + 1); g.put(g.x, g.y + k * (rows + 1), t); }
                g.y += rows + 1;
            }
            PuzzleDef def = ok && g.receiver("r1", null, rnd) ? g.finish(id, diff, 5, points, seconds, PuzzleDef.View.FLOORS, rnd) : null;
            if (def != null) return def;
        }
        return null;
    }

    private static int wrongCount(LaserBoard b, List<int[]> mirrors, List<Boolean> solution) {
        int n = 0;
        for (int i = 0; i < mirrors.size(); i++) if (b.get(mirrors.get(i)[0], mirrors.get(i)[1]).slash != solution.get(i)) n++;
        return n;
    }

    /** One beam of an expert puzzle, built like {@link #buildPath} but in a shared set of used cells with its own colour. */
    private static boolean buildLane(LaserBoard b, int emitterY, int turns, Random rnd, Set<String> used,
                                     List<int[]> mirrors, List<Boolean> solution, String mirrorPrefix, String receiverId, String color) {
        int x = 0, y = emitterY;
        Dir dir = Dir.E;
        Comp em = new Comp();
        em.type = Type.EMITTER;
        em.dir = dir;
        em.color = color;
        b.set(x, y, em);
        used.add(x + "," + y);
        for (int t = 0; t < turns; t++) {
            int max = 0, cx = x, cy = y;
            while (true) {
                int nx = cx + dir.dx, ny = cy + dir.dy;
                if (!b.inside(nx, ny) || used.contains(nx + "," + ny)) break;
                cx = nx; cy = ny; max++;
            }
            if (max < 2) return false;
            int len = 2 + rnd.nextInt(max - 1);
            for (int i = 1; i < len; i++) used.add((x + dir.dx * i) + "," + (y + dir.dy * i));
            int mx = x + dir.dx * len, my = y + dir.dy * len;
            Dir out = rnd.nextBoolean() ? dir.left() : dir.right();
            boolean slash = dir.reflect(true) == out;
            if (!slash && dir.reflect(false) != out) return false;
            Comp m = new Comp();
            m.type = Type.MIRROR;
            m.slash = slash;
            m.id = mirrorPrefix + (t + 1);
            b.set(mx, my, m);
            used.add(mx + "," + my);
            mirrors.add(new int[]{mx, my});
            solution.add(slash);
            x = mx; y = my; dir = out;
        }
        int cx = x, cy = y, len = 0;
        while (true) {
            int nx = cx + dir.dx, ny = cy + dir.dy;
            if (!b.inside(nx, ny) || used.contains(nx + "," + ny)) break;
            cx = nx; cy = ny; len++;
        }
        if (len < 1) return false;
        int stop = 1 + rnd.nextInt(len);
        int rx = x + dir.dx * stop, ry = y + dir.dy * stop;
        for (int i = 1; i < stop; i++) used.add((x + dir.dx * i) + "," + (y + dir.dy * i));
        Comp r = new Comp();
        r.type = Type.RECEIVER;
        r.id = receiverId;
        r.needColor = color;
        b.set(rx, ry, r);
        used.add(rx + "," + ry);
        return true;
    }

    private static boolean solutionOf(List<int[]> mirrors, boolean[] solution, int[] m) {
        for (int i = 0; i < mirrors.size() && i < solution.length; i++)
            if (mirrors.get(i)[0] == m[0] && mirrors.get(i)[1] == m[1]) return solution[i];
        return false;
    }

    private static int wrong(LaserBoard b, List<int[]> mirrors, boolean[] solution) {
        int n = 0;
        for (int i = 0; i < mirrors.size() && i < solution.length; i++)
            if (b.get(mirrors.get(i)[0], mirrors.get(i)[1]).slash != solution[i]) n++;
        return n;
    }

    private static boolean buildPath(LaserBoard b, int turns, Random rnd, List<int[]> mirrors, boolean[] slashOut) {
        int w = b.width(), h = b.height();
        int x = 0, y = 1 + rnd.nextInt(Math.max(1, h - 2));
        Dir dir = Dir.E;
        Comp em = new Comp();
        em.type = Type.EMITTER;
        em.dir = dir;
        em.color = "RED";
        b.set(x, y, em);
        Set<String> used = new HashSet<>();
        used.add(x + "," + y);

        for (int t = 0; t < turns; t++) {
            int max = 0;
            int cx = x, cy = y;
            while (true) {
                int nx = cx + dir.dx, ny = cy + dir.dy;
                if (!b.inside(nx, ny) || used.contains(nx + "," + ny)) break;
                cx = nx; cy = ny; max++;
            }
            if (max < 2) return false;
            int len = 2 + rnd.nextInt(max - 1);          // 2 .. max cells ahead; the last one holds the mirror
            for (int i = 1; i < len; i++) used.add((x + dir.dx * i) + "," + (y + dir.dy * i));
            int mx = x + dir.dx * len, my = y + dir.dy * len;
            Dir out = rnd.nextBoolean() ? dir.left() : dir.right();
            // the turn is made by a '/' or a '\': the one that sends the beam from `dir` to `out`
            boolean slash = dir.reflect(true) == out;
            if (!slash && dir.reflect(false) != out) return false;
            Comp m = new Comp();
            m.type = Type.MIRROR;
            m.slash = slash;
            m.id = "m" + (t + 1);
            b.set(mx, my, m);
            used.add(mx + "," + my);
            mirrors.add(new int[]{mx, my});
            if (t < slashOut.length) slashOut[t] = slash;
            x = mx; y = my; dir = out;
        }
        // the last stretch ends in the receiver
        int cx = x, cy = y, len = 0;
        while (true) {
            int nx = cx + dir.dx, ny = cy + dir.dy;
            if (!b.inside(nx, ny) || used.contains(nx + "," + ny)) break;
            cx = nx; cy = ny; len++;
        }
        if (len < 1) return false;
        int stop = 1 + rnd.nextInt(len);
        int rx = x + dir.dx * stop, ry = y + dir.dy * stop;
        for (int i = 1; i < stop; i++) used.add((x + dir.dx * i) + "," + (y + dir.dy * i));
        Comp r = new Comp();
        r.type = Type.RECEIVER;
        r.id = "r1";
        b.set(rx, ry, r);
        return !mirrors.isEmpty() || turns == 0;
    }
}
