package nl.kmc.chaos;

/**
 * The turning floor as numbers: a hub and three rings of sixteen tiles. It knows how far every ring has turned, which tiles are open,
 * and so whether there is floor at a point. The picture and the invisible blocks both follow this; nothing here touches Bukkit.
 */
final class Disc {

    static final int RINGS = 3, SECTORS = 16, TILES = 1 + RINGS * SECTORS;
    /** Ticks a tile needs to fall away or to come back. */
    static final int FALL = 12;
    private static final double TWO_PI = Math.PI * 2;

    final double radius;
    /** The outer edge of the hub (0) and of every ring. */
    final double[] edge = new double[RINGS + 1];
    final double[] angle = new double[RINGS + 1], speed = new double[RINGS + 1], wanted = new double[RINGS + 1];
    /** How far a tile has slid outwards, and how fast it is going. */
    final double[] slide = new double[TILES], slideSpeed = new double[TILES];
    /** How many blocks a tile has come up (the staircase). */
    final int[] level = new int[TILES];
    /** The cake: how far the four slices have drifted apart, and how fast. */
    double split, splitSpeed;
    static final int SLICES = 4;
    /** Extra turn of a ring, to bring the rings in line. */
    private final double[] nudge = new double[RINGS + 1];
    private final int[] shift = new int[RINGS + 1];
    private final int[] openedAt = new int[TILES], closedAt = new int[TILES];
    private final boolean[] open = new boolean[TILES], lost = new boolean[TILES];
    /** Rings that are still there. */
    int rings = RINGS;
    int now;

    Disc(double radius) {
        this.radius = radius;
        for (int i = 0; i <= RINGS; i++) edge[i] = radius * (i + 1) / (RINGS + 1);
        java.util.Arrays.fill(closedAt, -1000);
    }

    static int tile(int ring, int sector) { return ring == 0 ? 0 : 1 + (ring - 1) * SECTORS + Math.floorMod(sector, SECTORS); }
    static int ring(int tile) { return tile == 0 ? 0 : 1 + (tile - 1) / SECTORS; }
    static int sector(int tile) { return tile == 0 ? 0 : (tile - 1) % SECTORS; }

    double reach() { return edge[rings]; }
    double middle(int tile) { int r = ring(tile); return r == 0 ? 0 : (edge[r - 1] + edge[r]) / 2; }
    /** The angle of the middle of a tile, now. */
    double tileAngle(int tile) { return angle[ring(tile)] + (sector(tile) + 0.5) * TWO_PI / SECTORS; }

    void tick() {
        now++;
        for (int i = 0; i <= RINGS; i++) {
            speed[i] += (wanted[i] - speed[i]) * 0.06;
            angle[i] = (angle[i] + turn(i)) % TWO_PI;
        }
    }

    /** How fast a ring really turns. */
    double turn(int ring) { return speed[ring] + nudge[ring]; }

    /** From here on the seams of the rings are brought together, so a slice or a step goes from the hub to the edge. */
    void lineUp() {
        for (int i = 1; i <= RINGS; i++) shift[i] = (int) Math.round((angle[i] - angle[1]) / TWO_PI * SECTORS);
    }

    /** Call every tick while the rings have to be in line. */
    void keepInLine() {
        for (int i = 2; i <= RINGS; i++) nudge[i] = Math.IEEEremainder(angle[1] + shift[i] * TWO_PI / SECTORS - angle[i], TWO_PI) * 0.12;
    }

    /** The place of a tile counted from the same seam in every ring, 0..15. */
    int step(int tile) { return Math.floorMod(sector(tile) + shift[ring(tile)], SECTORS); }
    int slice(int tile) { return step(tile) * SLICES / SECTORS; }
    /** The way a slice drifts. */
    double sliceAngle(int slice) { return angle[1] + (slice + 0.5) * TWO_PI / SLICES; }

    void open(int tile) { if (!open[tile]) { open[tile] = true; openedAt[tile] = now; } }
    /** The tile comes up again; it carries you when it is back in its place. */
    void close(int tile) { if (open[tile] && !lost[tile]) { open[tile] = false; closedAt[tile] = now; } }
    void closeAll() { for (int i = 0; i < TILES; i++) { close(i); slide[i] = slideSpeed[i] = 0; level[i] = 0; } split = splitSpeed = 0; java.util.Arrays.fill(nudge, 0); }
    boolean isOpen(int tile) { return open[tile]; }

    /** The outer ring falls away for good. */
    void loseRing() {
        if (rings <= 1) return;
        for (int s = 0; s < SECTORS; s++) { int t = tile(rings, s); open(t); lost[t] = true; }
        rings--;
    }

    boolean holds(int tile) { return !open[tile] && now - closedAt[tile] >= FALL; }

    /** How far the tile has gone: 0 = in place, 1 = out of sight. */
    double gone(int tile, int ahead) {
        double t = now + ahead;
        double p = open[tile] ? (t - openedAt[tile]) / FALL : 1 - (t - closedAt[tile]) / FALL;
        return Math.max(0, Math.min(1, p));
    }

    /** The tile at a point from the middle, or -1; open tiles count too. */
    int tileAt(double x, double z) {
        double r = Math.hypot(x, z);
        if (r < edge[0]) return 0;
        if (split > 0.01) {
            for (int k = 0; k < SLICES; k++) {
                double a = sliceAngle(k), sx = x - Math.cos(a) * split, sz = z - Math.sin(a) * split, sr = Math.hypot(sx, sz);
                for (int ring = 1; ring <= RINGS; ring++) {
                    if (sr < edge[ring - 1] || sr >= edge[ring]) continue;
                    int t = tile(ring, sectorAt(ring, sx, sz));
                    if (slice(t) == k) return t;
                }
            }
            return -1;
        }
        for (int ring = 1; ring <= RINGS; ring++) {
            int t = tile(ring, sectorAt(ring, x, z));
            if (r >= edge[ring - 1] + slide[t] && r < edge[ring] + slide[t]) return t;
        }
        return -1;
    }

    private int sectorAt(int ring, double x, double z) {
        double a = Math.atan2(z, x) - angle[ring];
        return Math.floorMod((int) Math.floor(a / TWO_PI * SECTORS), SECTORS);
    }

    boolean solid(double x, double z) { int t = tileAt(x, z); return t >= 0 && holds(t); }
}
