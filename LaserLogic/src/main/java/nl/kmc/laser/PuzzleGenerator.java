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
        for (int attempt = 0; attempt < 300; attempt++) {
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
                lock.unlockedBy = "r" + k;
            }
            PuzzleDef def = new PuzzleDef(id, PuzzleDef.Difficulty.EXPERT, b, points, seconds);
            if (def.validate().isEmpty()) return def;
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
