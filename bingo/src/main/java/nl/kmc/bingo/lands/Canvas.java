package nl.kmc.bingo.lands;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** The whole world of Bingo as a drawing in memory: blocks as text ("wheat[age=7]"), so it can be built and tested without a server. */
public final class Canvas {

    public static final int HALF = 85, MIN_Y = 48, MAX_Y = 124, SIZE = HALF * 2;
    private static final String AIR = "air";

    private final short[] cells = new short[SIZE * SIZE * (MAX_Y - MIN_Y)];
    private final List<String> palette = new ArrayList<>(List.of(AIR));
    private final Map<String, Short> index = new HashMap<>(Map.of(AIR, (short) 0));

    public static boolean inside(int x, int y, int z) { return x >= -HALF && x < HALF && z >= -HALF && z < HALF && y >= MIN_Y && y < MAX_Y; }
    private static int at(int x, int y, int z) { return ((y - MIN_Y) * SIZE + z + HALF) * SIZE + x + HALF; }

    public void set(int x, int y, int z, String block) {
        if (!inside(x, y, z)) return;
        cells[at(x, y, z)] = index.computeIfAbsent(block, b -> { palette.add(b); return (short) (palette.size() - 1); });
    }

    public String get(int x, int y, int z) { return inside(x, y, z) ? palette.get(cells[at(x, y, z)]) : AIR; }
    public boolean empty(int x, int y, int z) { return !inside(x, y, z) || cells[at(x, y, z)] == 0; }

    /** The name without the state: "wheat[age=7]" is wheat. */
    public String kind(int x, int y, int z) { return kindOf(get(x, y, z)); }
    public static String kindOf(String block) { int i = block.indexOf('['); return i < 0 ? block : block.substring(0, i); }

    public void air(int x, int y, int z, String block) { if (empty(x, y, z)) set(x, y, z, block); }

    public void box(int x1, int y1, int z1, int x2, int y2, int z2, String block) {
        for (int y = Math.min(y1, y2); y <= Math.max(y1, y2); y++) for (int z = Math.min(z1, z2); z <= Math.max(z1, z2); z++) for (int x = Math.min(x1, x2); x <= Math.max(x1, x2); x++) set(x, y, z, block);
    }

    /** An egg with these radii; a hole in it when {@code in} is above 0 (part of the radius). */
    public void egg(double cx, double cy, double cz, double rx, double ry, double rz, double in, String... of) {
        for (int y = (int) Math.floor(cy - ry); y <= cy + ry; y++) for (int z = (int) Math.floor(cz - rz); z <= cz + rz; z++) for (int x = (int) Math.floor(cx - rx); x <= cx + rx; x++) {
            double d = Math.sqrt(sq((x - cx) / rx) + sq((y - cy) / ry) + sq((z - cz) / rz));
            if (d <= 1.02 && d >= in) set(x, y, z, of[Math.floorMod(x * 7 + y * 13 + z * 5 + x * z, of.length)]);
        }
    }

    public void ball(double x, double y, double z, double r, String... of) { egg(x, y, z, r, r, r, 0, of); }

    public void disc(double cx, int y, double cz, double r, String... of) {
        for (int z = (int) Math.floor(cz - r); z <= cz + r; z++) for (int x = (int) Math.floor(cx - r); x <= cx + r; x++)
            if (Math.hypot(x - cx, z - cz) <= r + 0.2) set(x, y, z, of[Math.floorMod(x * 3 + z * 5, of.length)]);
    }

    /** A thick line from one point to another, thinner towards the end when {@code r2} is smaller. */
    public void line(double x1, double y1, double z1, double x2, double y2, double z2, double r1, double r2, String... of) {
        int n = (int) Math.ceil(Math.max(1, Math.sqrt(sq(x2 - x1) + sq(y2 - y1) + sq(z2 - z1)) * 1.5));
        for (int i = 0; i <= n; i++) {
            double t = i / (double) n, r = r1 + (r2 - r1) * t;
            if (r < 0.8) set((int) Math.round(x1 + (x2 - x1) * t), (int) Math.round(y1 + (y2 - y1) * t), (int) Math.round(z1 + (z2 - z1) * t), of[i % of.length]);
            else ball(x1 + (x2 - x1) * t, y1 + (y2 - y1) * t, z1 + (z2 - z1) * t, r, of);
        }
    }

    /** The highest block of this column, or MIN_Y - 1. */
    public int top(int x, int z, int from) {
        for (int y = Math.min(MAX_Y - 1, from); y >= MIN_Y; y--) if (!empty(x, y, z)) return y;
        return MIN_Y - 1;
    }

    private static double sq(double v) { return v * v; }
}
