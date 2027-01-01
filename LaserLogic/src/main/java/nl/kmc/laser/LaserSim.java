package nl.kmc.laser;

import nl.kmc.laser.LaserBoard.Comp;
import nl.kmc.laser.LaserBoard.Dir;
import nl.kmc.laser.LaserBoard.Type;

import java.util.*;

/**
 * Deterministic beam tracing. The simulation is the single source of truth: which cells carry a beam and
 * which receivers are active. Particles only show its result. A beam state is (cell, direction, colour); a
 * state that is reached a second time is a loop and is not expanded again, and the number of steps is capped,
 * so a puzzle can never hang the server.
 */
public final class LaserSim {

    private LaserSim() { }

    /** A beam passing through a cell. */
    public record Seg(int x, int y, Dir dir, String color) {}

    /** Why a straight piece of a beam stops. */
    public enum End { TURN, WALL, ABSORBER, EDGE, BODY, RECEIVER, LOOP }

    /** A straight piece of a beam: from the middle of cell (x, y), {@code len} cells long, {@code dist} cells after its emitter. */
    public static final class Run {
        public final int x, y, dist;
        public final Dir dir;
        public final String color;
        public double len;
        public End end = End.LOOP;
        Run(int x, int y, Dir dir, String color, int dist) { this.x = x; this.y = y; this.dir = dir; this.color = color; this.dist = dist; }
        public double endX() { return x + dir.dx * len; }
        public double endY() { return y + dir.dy * len; }
        /** The cell the beam ends in or in front of. */
        public int[] target() { int n = (int) Math.ceil(len); return new int[]{x + dir.dx * n, y + dir.dy * n}; }
    }

    public static final class Result {
        public final List<Run> runs = new ArrayList<>();
        /** Where light goes from one teleporter to the other: x, y, to x, to y. */
        public final List<int[]> jumps = new ArrayList<>();
        public final List<String> jumpColors = new ArrayList<>();
        public final List<Seg> segments = new ArrayList<>();
        /** Receiver id to the colour of the beam that activates it. */
        public final Map<String, String> active = new LinkedHashMap<>();
        public boolean loop;
        public boolean stepLimit;
        public int steps;

        public boolean isActive(String receiverId) { return active.containsKey(receiverId); }
    }

    /**
     * Traces all beams. A mixer swallows the beams that reach it and sends out the mix of their colours (ColorMix) in its own
     * direction, so the trace is repeated with the mixer outputs as extra emitters until they stop changing (at most a few rounds).
     */
    public static Result trace(LaserBoard board, int maxSteps) { return trace(board, maxSteps, Set.of()); }

    /** @param bodies empty cells somebody stands in ({@code y * width + x}): the beam stops there. Gates open while their receiver is lit, so that needs more rounds too. */
    public static Result trace(LaserBoard board, int maxSteps, Set<Integer> bodies) {
        boolean gates = !board.find(Type.GATE).isEmpty();
        Set<String> lit = Set.of();
        Map<String, String> mixed = new HashMap<>();           // mixer cell "x,y" -> colour it sends out
        Result r = null;
        for (int round = 0; round < (gates ? 14 : 6); round++) {
            Map<String, Set<String>> arrived = new HashMap<>();
            r = traceOnce(board, maxSteps, mixed, arrived, lit, bodies);
            Map<String, String> next = new HashMap<>();
            for (var en : arrived.entrySet()) {
                String c = ColorMix.mix(en.getValue());
                if (c != null) next.put(en.getKey(), c);
            }
            if (next.equals(mixed) && (!gates || lit.equals(r.active.keySet()))) return r;
            mixed = next;
            lit = new HashSet<>(r.active.keySet());
        }
        return r;
    }

    private static Result traceOnce(LaserBoard board, int maxSteps, Map<String, String> mixed, Map<String, Set<String>> arrived, Set<String> lit, Set<Integer> bodies) {
        Result r = new Result();
        Deque<Beam> queue = new ArrayDeque<>();
        Set<Seg> seen = new HashSet<>();
        for (int[] p : board.find(Type.EMITTER)) {
            Comp e = board.get(p[0], p[1]);
            queue.add(start(r, p[0], p[1], e.dir, e.color, 0));
        }
        for (var en : mixed.entrySet()) {
            String[] xy = en.getKey().split(",");
            int mx = Integer.parseInt(xy[0]), my = Integer.parseInt(xy[1]);
            Comp m = board.get(mx, my);
            if (m != null && m.type == Type.MIXER) queue.add(start(r, mx, my, m.dir, en.getValue(), 0));
        }
        while (!queue.isEmpty()) {
            if (r.steps >= maxSteps) { r.stepLimit = true; break; }
            Beam beam = queue.poll();
            Seg b = beam.at();
            Run run = beam.run();
            if (!seen.add(b)) { r.loop = true; continue; }
            r.steps++;

            int nx = b.x() + b.dir().dx, ny = b.y() + b.dir().dy;
            if (!board.inside(nx, ny)) { run.len += 0.5; run.end = End.EDGE; continue; }
            int far = run.dist + (int) run.len + 1;
            Comp c = board.get(nx, ny);
            Type t = c == null ? Type.EMPTY : c.type;
            switch (t) {
                case WALL, ABSORBER, EMITTER -> { run.len += 0.5; run.end = t == Type.ABSORBER ? End.ABSORBER : End.WALL; }            // the beam ends in front of it
                case EMPTY, GATE -> {
                    if (t == Type.GATE && !lit.contains(c.unlockedBy)) { run.len += 0.5; run.end = End.WALL; continue; }
                    if (bodies.contains(ny * board.width() + nx)) { run.len += 0.7; run.end = End.BODY; continue; }
                    run.len++;
                    r.segments.add(new Seg(nx, ny, b.dir(), b.color()));
                    queue.add(new Beam(new Seg(nx, ny, b.dir(), b.color()), run));
                }
                case MIRROR -> {
                    Dir out = b.dir().reflect(c.slash);
                    r.segments.add(new Seg(nx, ny, out, b.color()));
                    turn(run);
                    queue.add(start(r, nx, ny, out, b.color(), far));
                }
                case SPLITTER -> {
                    r.segments.add(new Seg(nx, ny, b.dir(), b.color()));
                    turn(run);
                    queue.add(start(r, nx, ny, b.dir().left(), b.color(), far));
                    queue.add(start(r, nx, ny, b.dir().right(), b.color(), far));
                }
                case PRISM -> {                                 // red to the left, green straight on, blue to the right
                    r.segments.add(new Seg(nx, ny, b.dir(), b.color()));
                    turn(run);
                    Set<Character> parts = ColorMix.parts(b.color());
                    if (parts == null) { queue.add(start(r, nx, ny, b.dir(), b.color(), far)); continue; }
                    if (parts.contains('R')) queue.add(start(r, nx, ny, b.dir().left(), "RED", far));
                    if (parts.contains('G')) queue.add(start(r, nx, ny, b.dir(), "GREEN", far));
                    if (parts.contains('B')) queue.add(start(r, nx, ny, b.dir().right(), "BLUE", far));
                }
                case FILTER -> {
                    r.segments.add(new Seg(nx, ny, b.dir(), c.color));
                    turn(run);
                    queue.add(start(r, nx, ny, b.dir(), c.color, far));
                }
                case MIXER -> {
                    r.segments.add(new Seg(nx, ny, b.dir(), b.color()));
                    turn(run);
                    arrived.computeIfAbsent(nx + "," + ny, k -> new TreeSet<>()).add(b.color());
                }
                case TELEPORTER -> {
                    r.segments.add(new Seg(nx, ny, b.dir(), b.color()));
                    turn(run);
                    int[] to = board.partnerOf(nx, ny);
                    if (to != null) {
                        r.segments.add(new Seg(to[0], to[1], b.dir(), b.color()));
                        r.jumps.add(new int[]{nx, ny, to[0], to[1]});
                        r.jumpColors.add(b.color());
                        queue.add(start(r, to[0], to[1], b.dir(), b.color(), far));
                    }
                }
                case RECEIVER -> {
                    r.segments.add(new Seg(nx, ny, b.dir(), b.color()));
                    run.len += 0.5;
                    run.end = End.RECEIVER;
                    boolean colourOk = c.needColor == null || c.needColor.equalsIgnoreCase(b.color());
                    boolean dirOk = c.needDir == null || c.needDir == b.dir();
                    if (colourOk && dirOk && c.id != null) r.active.putIfAbsent(c.id, b.color());
                }
            }
        }
        return r;
    }

    /** A beam on its way, and the straight piece it is drawing. */
    private record Beam(Seg at, Run run) { }

    private static Beam start(Result r, int x, int y, Dir dir, String color, int dist) {
        Run run = new Run(x, y, dir, color, dist);
        r.runs.add(run);
        return new Beam(new Seg(x, y, dir, color), run);
    }

    private static void turn(Run run) { run.len++; run.end = End.TURN; }

    /** True when every goal receiver is active. */
    public static boolean solved(LaserBoard board, Result r) {
        Set<String> goals = board.goalReceivers();
        if (goals.isEmpty()) return false;
        for (String id : goals) if (!r.isActive(id)) return false;
        return true;
    }

    public static boolean solved(LaserBoard board, int maxSteps) {
        return solved(board, trace(board, maxSteps));
    }

    /** May this mirror be turned right now: rotatable, and its unlocking receiver (if any) is active. */
    public static boolean canRotate(Comp c, Result current) {
        if (c == null || c.type != Type.MIRROR || !c.rotatable) return false;
        return c.unlockedBy == null || current.isActive(c.unlockedBy);
    }

    // ── Solving (used to validate puzzles, hints and the generator) ───────────

    /** The mirrors a player can turn, in reading order. */
    public static List<int[]> rotatableMirrors(LaserBoard board) {
        List<int[]> out = new ArrayList<>();
        for (int[] p : board.find(Type.MIRROR)) if (board.get(p[0], p[1]).rotatable) out.add(p);
        return out;
    }

    /**
     * Finds the orientation of every rotatable mirror that solves the board (locks are ignored: the solver
     * only answers "is there a solution"). Returns mirror cell key "x,y" to slash, or null when none exists
     * or there are too many mirrors to search.
     */
    public static Map<String, Boolean> solve(LaserBoard board, int maxSteps) {
        List<int[]> mirrors = rotatableMirrors(board);
        if (mirrors.size() > 16) return null;
        LaserBoard work = board.copy();
        int n = mirrors.size();
        Map<String, Boolean> best = null;
        int bestFlips = Integer.MAX_VALUE;
        for (int mask = 0; mask < (1 << n); mask++) {
            int flips = 0;
            for (int i = 0; i < n; i++) {
                int[] p = mirrors.get(i);
                boolean slash = (mask & (1 << i)) != 0;
                work.get(p[0], p[1]).slash = slash;
                if (slash != board.get(p[0], p[1]).slash) flips++;
            }
            if (flips < bestFlips && solved(work, maxSteps)) {
                bestFlips = flips;
                best = new LinkedHashMap<>();
                for (int[] p : mirrors) best.put(p[0] + "," + p[1], work.get(p[0], p[1]).slash);
            }
        }
        return best;
    }
}
