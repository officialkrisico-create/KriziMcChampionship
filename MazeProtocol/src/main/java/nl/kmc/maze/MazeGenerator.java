package nl.kmc.maze;

import nl.kmc.maze.MazeLayout.Cell;
import nl.kmc.maze.MazeLayout.Dir;
import nl.kmc.maze.MazeLayout.Edge;
import nl.kmc.maze.MazeLayout.Gate;
import nl.kmc.maze.MazeLayout.GateType;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

/**
 * Makes a seeded maze: a perfect maze per floor, lifts between the floors, an exit far from the start, gates on the
 * shortest way to the exit and — for each gate — everything needed to open it, placed ONLY in cells the team can
 * reach before that gate. Hidden bonus rooms sit behind secret walls at dead ends. Because everything is placed by
 * reachability, the result is solvable by construction; {@link MazeVerifier} checks that independently.
 */
public final class MazeGenerator {

    private MazeGenerator() { }

    public record Params(int w, int d, int floors, List<GateType> gates, int bonusRooms, int timedSeconds) {
        public Params {
            gates = List.copyOf(gates);
            w = Math.max(3, w); d = Math.max(3, d); floors = Math.max(1, floors);
            bonusRooms = Math.max(0, bonusRooms);
            timedSeconds = Math.max(5, timedSeconds);
        }
    }

    /** The first layout from seed {@code seed}, {@code seed + 1}, ... that generates and verifies, or null. */
    public static MazeLayout generateVerified(long seed, Params p, int tries) {
        for (int i = 0; i < Math.max(1, tries); i++) {
            MazeLayout m = generate(seed + i, p);
            if (m != null && MazeVerifier.problems(m).isEmpty()) return m;
        }
        return null;
    }

    /** One attempt with exactly this seed; null when the maze is too small for what it has to hold. */
    public static MazeLayout generate(long seed, Params p) {
        Random rnd = new Random(seed);
        MazeLayout m = new MazeLayout(p.w(), p.d(), p.floors());
        m.seed = seed;
        for (int f = 0; f < p.floors(); f++) carveFloor(m, f, rnd);

        // lifts: each one a few cells away from where the previous one arrives
        Cell arrival = new Cell(0, 0, 0);
        List<Cell> arrivals = new ArrayList<>();
        arrivals.add(arrival);
        for (int f = 0; f < p.floors() - 1; f++) {
            Map<Cell, Integer> dist = distances(m, new Cell(f, arrival.x(), arrival.z()));
            List<Cell> far = new ArrayList<>();
            for (var en : dist.entrySet())
                if (en.getKey().f() == f && en.getValue() >= Math.max(3, (p.w() + p.d()) / 3)) far.add(en.getKey());
            if (far.isEmpty()) for (Cell c : dist.keySet()) if (c.f() == f) far.add(c);
            Collections.sort(far, (a, b) -> a.x() != b.x() ? a.x() - b.x() : a.z() - b.z());
            Cell lift = far.get(rnd.nextInt(far.size()));
            m.lifts.add(new int[]{f, lift.x(), lift.z()});
            arrival = new Cell(f + 1, lift.x(), lift.z());
            arrivals.add(arrival);
        }
        m.start = new Cell(0, 0, 0);

        // the exit: the farthest cell of the top floor from where the team arrives there
        Cell top = arrivals.get(arrivals.size() - 1);
        Map<Cell, Integer> fromTop = distances(m, p.floors() == 1 ? m.start : top);
        Cell exit = null;
        int best = -1;
        for (var en : fromTop.entrySet()) {
            if (en.getKey().f() != p.floors() - 1) continue;
            if (en.getValue() > best || (en.getValue() == best && exit != null && order(en.getKey()) < order(exit))) { best = en.getValue(); exit = en.getKey(); }
        }
        if (exit == null || exit.equals(m.start)) return null;
        m.exit = exit;

        m.path = shortestPath(m, m.start, m.exit);
        if (m.path.isEmpty()) return null;

        // bonus rooms: dead ends off the path become secret rooms
        Set<Cell> onPath = new HashSet<>(m.path);
        List<Cell> leaves = new ArrayList<>();
        for (int f = 0; f < p.floors(); f++)
            for (int x = 0; x < p.w(); x++)
                for (int z = 0; z < p.d(); z++) {
                    Cell c = new Cell(f, x, z);
                    if (onPath.contains(c) || c.equals(m.start) || c.equals(m.exit) || m.hasLift(c)) continue;
                    if (m.degree(c) == 1 && !m.hasLift(otherEnd(m, c))) leaves.add(c);
                }
        Collections.shuffle(leaves, rnd);
        for (Cell leaf : leaves) {
            if (m.secret.size() >= p.bonusRooms()) break;
            Dir to = null;
            for (Dir dir : Dir.values()) if (m.open(leaf, dir)) to = dir;
            if (to == null || m.isSecretRoom(leaf.step(to)) || m.hasLift(leaf.step(to))) continue;
            m.secret.put(leaf, to);
        }

        // gates on the path, spread evenly, never next to each other
        int k = p.gates().size();
        List<Integer> edgeIdx = new ArrayList<>();
        int len = m.path.size();
        if (len < 2 * k + 2) return null;
        for (int j = 0; j < k; j++) {
            int want = (int) Math.round((j + 1) * (len - 1) / (double) (k + 1));
            int pick = -1;
            for (int off = 0; off < len && pick < 0; off++) {
                for (int sign : new int[]{0, 1, -1}) {
                    int i = want + sign * off;
                    if (i < 1 || i >= len - 1) continue;
                    Cell a = m.path.get(i), b = m.path.get(i + 1);
                    if (a.f() != b.f()) continue;
                    boolean clash = false;
                    for (int used : edgeIdx) if (Math.abs(used - i) < 3) clash = true;
                    if (clash) continue;
                    pick = i;
                    break;
                }
            }
            if (pick < 0) return null;
            edgeIdx.add(pick);
        }
        Collections.sort(edgeIdx);
        for (int j = 0; j < k; j++) {
            int i = edgeIdx.get(j);
            m.gates.add(new Gate(j, p.gates().get(j), Edge.of(m.path.get(i), m.path.get(i + 1))));
        }

        // supplies for each gate: cells the team can reach while this gate and the later ones are shut
        Set<Cell> taken = new HashSet<>();
        taken.add(m.start); taken.add(m.exit);
        for (int[] l : m.lifts) { taken.add(new Cell(l[0], l[1], l[2])); taken.add(new Cell(l[0] + 1, l[1], l[2])); }
        for (Gate g : m.gates) { taken.add(g.edge.a()); taken.add(g.edge.b()); }
        Set<Cell> before = new HashSet<>();
        for (Gate g : m.gates) {
            Set<Cell> reach = m.reachable(m.gatesFrom(g.index));
            List<Cell> fresh = new ArrayList<>();
            for (Cell c : reach) if (!before.contains(c)) fresh.add(c);
            int need = switch (g.type) { case CODE -> 3; case SWITCHES, PLATES -> 2; default -> 1; };
            List<Cell> picks = pick(m, fresh, reach, taken, need, rnd);
            if (picks == null) return null;
            g.cells.addAll(picks);
            taken.addAll(picks);
            switch (g.type) {
                case CODE -> { g.code = new int[]{rnd.nextInt(10), rnd.nextInt(10), rnd.nextInt(10)}; }
                case SWITCHES -> {
                    List<Integer> o = new ArrayList<>(List.of(0, 1, 2));
                    Collections.shuffle(o, rnd);
                    g.order = new int[]{o.get(0), o.get(1), o.get(2)};
                }
                case TIMED -> g.seconds = p.timedSeconds();
                default -> { }
            }
            before = reach;
        }
        return m;
    }

    // ── Building blocks ───────────────────────────────────────────────────────

    private static int order(Cell c) { return c.x() * 1000 + c.z(); }

    private static Cell otherEnd(MazeLayout m, Cell c) {
        for (Dir dir : Dir.values()) if (m.open(c, dir)) return c.step(dir);
        return c;
    }

    /** Depth-first maze on one floor. */
    private static void carveFloor(MazeLayout m, int f, Random rnd) {
        boolean[][] seen = new boolean[m.w][m.d];
        ArrayDeque<Cell> stack = new ArrayDeque<>();
        Cell s = new Cell(f, rnd.nextInt(m.w), rnd.nextInt(m.d));
        seen[s.x()][s.z()] = true;
        stack.push(s);
        while (!stack.isEmpty()) {
            Cell c = stack.peek();
            List<Dir> options = new ArrayList<>();
            for (Dir dir : Dir.values()) {
                Cell n = c.step(dir);
                if (n.x() >= 0 && n.x() < m.w && n.z() >= 0 && n.z() < m.d && !seen[n.x()][n.z()]) options.add(dir);
            }
            if (options.isEmpty()) { stack.pop(); continue; }
            Dir dir = options.get(rnd.nextInt(options.size()));
            m.carve(c, dir);
            Cell n = c.step(dir);
            seen[n.x()][n.z()] = true;
            stack.push(n);
        }
    }

    private static Map<Cell, Integer> distances(MazeLayout m, Cell from) {
        Map<Cell, Integer> dist = new java.util.LinkedHashMap<>();
        ArrayDeque<Cell> q = new ArrayDeque<>();
        dist.put(from, 0);
        q.add(from);
        while (!q.isEmpty()) {
            Cell c = q.poll();
            for (Cell n : neighbors(m, c)) if (!dist.containsKey(n)) { dist.put(n, dist.get(c) + 1); q.add(n); }
        }
        return dist;
    }

    /** Neighbours while the maze is still being made (no gates, no secret rooms yet). */
    private static List<Cell> neighbors(MazeLayout m, Cell c) { return m.neighbors(c, Set.of()); }

    private static List<Cell> shortestPath(MazeLayout m, Cell from, Cell to) {
        Map<Cell, Cell> parent = new HashMap<>();
        ArrayDeque<Cell> q = new ArrayDeque<>();
        parent.put(from, from);
        q.add(from);
        while (!q.isEmpty()) {
            Cell c = q.poll();
            if (c.equals(to)) break;
            for (Cell n : m.neighbors(c, Set.of())) if (!parent.containsKey(n)) { parent.put(n, c); q.add(n); }
        }
        if (!parent.containsKey(to)) return List.of();
        List<Cell> path = new ArrayList<>();
        for (Cell c = to; !c.equals(from); c = parent.get(c)) path.add(c);
        path.add(from);
        Collections.reverse(path);
        return path;
    }

    /**
     * {@code need} distinct free cells: from the newly opened part first (dead ends before the rest), then from
     * anything reachable. Null when there is not enough room.
     */
    private static List<Cell> pick(MazeLayout m, List<Cell> fresh, Set<Cell> reach, Set<Cell> taken, int need, Random rnd) {
        List<Cell> out = new ArrayList<>();
        for (List<Cell> pool : List.of(fresh, new ArrayList<>(reach))) {
            List<Cell> free = new ArrayList<>();
            for (Cell c : pool) if (!taken.contains(c) && !out.contains(c)) free.add(c);
            free.sort((a, b) -> order(a) - order(b) + a.f() * 100000 - b.f() * 100000);
            Collections.shuffle(free, rnd);
            free.sort((a, b) -> Integer.compare(m.degree(a) == 1 ? 0 : 1, m.degree(b) == 1 ? 0 : 1));   // dead ends first
            for (Cell c : free) {
                if (out.size() >= need) break;
                out.add(c);
            }
            if (out.size() >= need) return out;
        }
        return null;
    }
}
