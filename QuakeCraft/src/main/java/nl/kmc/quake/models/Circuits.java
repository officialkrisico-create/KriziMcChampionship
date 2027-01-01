package nl.kmc.quake.models;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** The lines of light in the floor as a net of cells, so a pulse can follow them to a place. */
public final class Circuits {

    public record Cell(int x, int z) { }

    private final Set<Cell> cells = new HashSet<>();

    public void add(int x, int z) { cells.add(new Cell(x, z)); }
    public int size() { return cells.size(); }

    /** The roads that lead to (x, z), from far to near: at most {@code max}, all ending at the line closest by. Empty when there is none within {@code reach}. */
    public List<List<Cell>> to(int x, int z, int reach, int steps, int max) {
        Cell start = null;
        double best = reach * (double) reach + 1;
        for (Cell c : cells) { double d = Math.pow(c.x - x, 2) + Math.pow(c.z - z, 2); if (d < best) { best = d; start = c; } }
        if (start == null) return List.of();
        Map<Cell, Cell> next = new HashMap<>();
        Map<Cell, Integer> far = new HashMap<>();
        List<Cell> order = new ArrayList<>();
        ArrayDeque<Cell> queue = new ArrayDeque<>(List.of(start));
        far.put(start, 0);
        while (!queue.isEmpty()) {
            Cell c = queue.poll();
            order.add(c);
            if (far.get(c) >= steps) continue;
            for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) {
                Cell n = new Cell(c.x + dx, c.z + dz);
                if (!cells.contains(n) || far.containsKey(n)) continue;
                far.put(n, far.get(c) + 1);
                next.put(n, c);
                queue.add(n);
            }
        }
        List<List<Cell>> roads = new ArrayList<>();
        List<Cell> begun = new ArrayList<>();
        for (int i = order.size() - 1; i > 0 && roads.size() < max; i--) {
            Cell c = order.get(i);
            if (begun.stream().anyMatch(b -> Math.abs(b.x - c.x) + Math.abs(b.z - c.z) < 5)) continue;      // not twice the same road
            begun.add(c);
            List<Cell> road = new ArrayList<>();
            for (Cell k = c; k != null; k = next.get(k)) road.add(k);
            roads.add(road);
        }
        return roads;
    }
}
