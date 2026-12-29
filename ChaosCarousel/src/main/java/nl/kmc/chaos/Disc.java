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
            angle[i] = (angle[i] + speed[i]) % TWO_PI;
        }
    }

    void open(int tile) { if (!open[tile]) { open[tile] = true; openedAt[tile] = now; } }
    /** The tile comes up again; it carries you when it is back in its place. */
    void close(int tile) { if (open[tile] && !lost[tile]) { open[tile] = false; closedAt[tile] = now; } }
    void closeAll() { for (int i = 0; i < TILES; i++) { close(i); slide[i] = slideSpeed[i] = 0; } }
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
