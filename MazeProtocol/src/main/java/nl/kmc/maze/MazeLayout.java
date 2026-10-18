package nl.kmc.maze;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * A multilevel maze as plain data, without Bukkit: cells on a grid per floor, the passages between them, the lifts
 * between floors, the gates (locks) on the way to the exit with everything a team needs to open them, and the hidden
 * bonus rooms behind secret walls. {@link MazeGenerator} makes it, {@link MazeVerifier} proves it can be solved.
 */
public final class MazeLayout {

    public enum Dir {
        E(1, 0), S(0, 1), W(-1, 0), N(0, -1);

        public final int dx, dz;
        Dir(int dx, int dz) { this.dx = dx; this.dz = dz; }

        public Dir opposite() { return values()[(ordinal() + 2) % 4]; }
    }

    /** A cell: floor {@code f} (0 = bottom), column {@code x}, row {@code z}. */
    public record Cell(int f, int x, int z) {
        public Cell step(Dir d) { return new Cell(f, x + d.dx, z + d.dz); }
    }

    /** Two cells next to each other on one floor, in a fixed order, so an edge can be compared. */
    public record Edge(Cell a, Cell b) {
        public static Edge of(Cell p, Cell q) {
            boolean swap = p.f() > q.f() || (p.f() == q.f() && (p.x() > q.x() || (p.x() == q.x() && p.z() > q.z())));
            return swap ? new Edge(q, p) : new Edge(p, q);
        }
    }

    public enum GateType { KEY, CODE, SWITCHES, PLATES, POWER, TIMED, BRIDGE }

    /**
     * A closed passage on the way to the exit and what opens it. {@code cells} depends on the type:
     * KEY [key], CODE [clue 1, 2, 3], SWITCHES [switch room, order clue], PLATES [plate A, plate B],
     * POWER [energy cell], TIMED [lever], BRIDGE [lever].
     */
    public static final class Gate {
        public final int index;                 // 0-based, in the order the team meets them
        public final GateType type;
        public final Edge edge;
        public final List<Cell> cells = new ArrayList<>();
        public int[] code = new int[0];         // CODE: the digits
        public int[] order = new int[0];        // SWITCHES: the order of the lamps, e.g. {2, 0, 1}
        public int seconds;                     // TIMED: how long the passage stays open

        public Gate(int index, GateType type, Edge edge) { this.index = index; this.type = type; this.edge = edge; }
    }

    public final int w, d, floors;
    private final boolean[][][] east, south;
    /** Lifts: {floor, x, z} connects that cell with the same column one floor up. */
    public final List<int[]> lifts = new ArrayList<>();
    public final List<Gate> gates = new ArrayList<>();
    /** Bonus rooms behind a secret wall: the room, and the direction of the wall (towards the maze). */
    public final Map<Cell, Dir> secret = new HashMap<>();
    public Cell start, exit;
    public List<Cell> path = List.of();
    public long seed;

    public MazeLayout(int w, int d, int floors) {
        this.w = w; this.d = d; this.floors = floors;
        this.east = new boolean[floors][w][d];
        this.south = new boolean[floors][w][d];
    }

    public boolean inside(int f, int x, int z) { return f >= 0 && f < floors && x >= 0 && x < w && z >= 0 && z < d; }

    /** True when a passage leads from the cell in direction {@code dir} (the maze structure, ignoring gates). */
    public boolean open(Cell c, Dir dir) {
        return switch (dir) {
            case E -> c.x() < w - 1 && east[c.f()][c.x()][c.z()];
            case S -> c.z() < d - 1 && south[c.f()][c.x()][c.z()];
            case W -> c.x() > 0 && east[c.f()][c.x() - 1][c.z()];
            case N -> c.z() > 0 && south[c.f()][c.x()][c.z() - 1];
        };
    }

    void carve(Cell c, Dir dir) {
        switch (dir) {
            case E -> east[c.f()][c.x()][c.z()] = true;
            case S -> south[c.f()][c.x()][c.z()] = true;
            case W -> east[c.f()][c.x() - 1][c.z()] = true;
            case N -> south[c.f()][c.x()][c.z() - 1] = true;
        }
    }

    public boolean hasLiftUp(Cell c) { for (int[] l : lifts) if (l[0] == c.f() && l[1] == c.x() && l[2] == c.z()) return true; return false; }
    public boolean hasLiftDown(Cell c) { for (int[] l : lifts) if (l[0] == c.f() - 1 && l[1] == c.x() && l[2] == c.z()) return true; return false; }
    public boolean hasLift(Cell c) { return hasLiftUp(c) || hasLiftDown(c); }

    public boolean isSecretRoom(Cell c) { return secret.containsKey(c); }

    /** The cells one step away, with the gates whose index is in {@code closed} blocking their edge. */
    public List<Cell> neighbors(Cell c, Set<Integer> closed) {
        List<Cell> out = new ArrayList<>(5);
        if (isSecretRoom(c)) return out;
        for (Dir dir : Dir.values()) {
            if (!open(c, dir)) continue;
            Cell n = c.step(dir);
            if (isSecretRoom(n) || blocked(c, n, closed)) continue;
            out.add(n);
        }
        if (hasLiftUp(c)) out.add(new Cell(c.f() + 1, c.x(), c.z()));
        if (hasLiftDown(c)) out.add(new Cell(c.f() - 1, c.x(), c.z()));
        return out;
    }

    private boolean blocked(Cell a, Cell b, Set<Integer> closed) {
        if (closed.isEmpty()) return false;
        Edge e = Edge.of(a, b);
        for (Gate g : gates) if (closed.contains(g.index) && g.edge.equals(e)) return true;
        return false;
    }

    /** Every cell reachable from the start while the gates in {@code closed} are shut. */
    public Set<Cell> reachable(Set<Integer> closed) {
        Set<Cell> seen = new LinkedHashSet<>();
        if (start == null) return seen;
        ArrayDeque<Cell> q = new ArrayDeque<>();
        q.add(start);
        seen.add(start);
        while (!q.isEmpty()) {
            Cell c = q.poll();
            for (Cell n : neighbors(c, closed)) if (seen.add(n)) q.add(n);
        }
        return seen;
    }

    /** Number of passages (and lifts) of a cell, secret rooms not counted. */
    public int degree(Cell c) { return neighbors(c, Set.of()).size(); }

    /** The whole set of gate indexes {@code from..gates.size()-1}. */
    public Set<Integer> gatesFrom(int from) {
        Set<Integer> s = new HashSet<>();
        for (int i = from; i < gates.size(); i++) s.add(i);
        return s;
    }

    public int cellCount() { return w * d * floors; }
}
