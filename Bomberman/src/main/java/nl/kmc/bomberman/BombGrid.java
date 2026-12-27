package nl.kmc.bomberman;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.List;
import java.util.Locale;
import java.util.Random;

/**
 * The rules of the field of Bomberman, without any Minecraft: a grid of cells (x, z) where every cell is empty, an unbreakable pillar
 * (at every odd x and odd z, like the classic game) or a breakable crate. Bombs blow up in a cross; a pillar stops the flames, a crate
 * stops them too but is destroyed. Zero-based, {@code width} and {@code depth} odd.
 */
public final class BombGrid {

    public enum Cell { EMPTY, PILLAR, CRATE }

    /** What a destroyed crate may leave behind. */
    public enum Powerup {
        BOMB_UP, FIRE_UP, SPEED_UP,
        /** Survives one flame (and is safe for a second afterwards). */
        SHIELD,
        /** The next bomb of the player burns straight through crates: every crate in range is destroyed and the flame goes on. */
        PIERCE;

        public static Powerup parse(String s) {
            if (s == null) return null;
            try { return valueOf(s.trim().toUpperCase(Locale.ROOT)); } catch (IllegalArgumentException e) { return null; }
        }
    }

    /** The cells a blast reaches (the first one is where the bomb lay) and the crates it destroys. */
    public record Blast(List<int[]> flames, List<int[]> crates) {}

    private final int width, depth;
    private final Cell[][] cells;

    private BombGrid(int width, int depth) {
        this.width = width;
        this.depth = depth;
        this.cells = new Cell[width][depth];
    }

    public int width() { return width; }

    public int depth() { return depth; }

    public boolean inside(int x, int z) { return x >= 0 && z >= 0 && x < width && z < depth; }

    public Cell at(int x, int z) { return inside(x, z) ? cells[x][z] : Cell.PILLAR; }

    /** Makes a width x depth field (both made odd, at least 5): pillars on the odd/odd cells and crates on {@code crateChance} of the rest, except
     *  around the spawn cells (the cell itself and the two cells next to it in each direction stay free, so nobody starts boxed in). */
    public static BombGrid generate(int width, int depth, double crateChance, List<int[]> spawns, Random rnd) {
        int w = Math.max(5, width % 2 == 0 ? width - 1 : width), d = Math.max(5, depth % 2 == 0 ? depth - 1 : depth);
        BombGrid g = new BombGrid(w, d);
        for (int x = 0; x < w; x++)
            for (int z = 0; z < d; z++)
                g.cells[x][z] = x % 2 == 1 && z % 2 == 1 ? Cell.PILLAR : rnd.nextDouble() < crateChance ? Cell.CRATE : Cell.EMPTY;
        for (int[] s : spawns) {
            for (int[] dir : new int[][]{{0, 0}, {1, 0}, {2, 0}, {-1, 0}, {-2, 0}, {0, 1}, {0, 2}, {0, -1}, {0, -2}}) {
                int x = s[0] + dir[0], z = s[1] + dir[1];
                if (g.inside(x, z) && g.cells[x][z] == Cell.CRATE) g.cells[x][z] = Cell.EMPTY;
            }
        }
        return g;
    }

    /** Up to {@code count} start cells, all on even/even cells (never a pillar): the corners first, then the middle of the edges, then inside. */
    public List<int[]> spawnCells(int count) {
        int mx = evenNear((width - 1) / 2), mz = evenNear((depth - 1) / 2);
        int[][] pref = {{0, 0}, {width - 1, depth - 1}, {width - 1, 0}, {0, depth - 1}, {mx, 0}, {mx, depth - 1}, {0, mz}, {width - 1, mz},
                {mx, mz}, {2, 2}, {width - 3, depth - 3}, {2, depth - 3}, {width - 3, 2}};
        List<int[]> out = new ArrayList<>();
        for (int[] p : pref) {
            if (out.size() >= count) break;
            boolean dup = false;
            for (int[] o : out) if (o[0] == p[0] && o[1] == p[1]) dup = true;
            if (!dup && inside(p[0], p[1]) && p[0] % 2 == 0 && p[1] % 2 == 0) out.add(p);
        }
        if (out.size() < count) {                   // many players: the other even cells, from the outside in
            List<int[]> rest = new ArrayList<>();
            for (int x = 0; x < width; x += 2) for (int z = 0; z < depth; z += 2) {
                boolean used = false;
                for (int[] o : out) if (o[0] == x && o[1] == z) used = true;
                if (!used) rest.add(new int[]{x, z});
            }
            final int cx = width / 2, cz = depth / 2;
            rest.sort((p, q) -> Integer.compare(Math.max(Math.abs(q[0] - cx), Math.abs(q[1] - cz)), Math.max(Math.abs(p[0] - cx), Math.abs(p[1] - cz))));
            for (int[] r : rest) { if (out.size() >= count) break; out.add(r); }
        }
        return out;
    }

    private static int evenNear(int v) { return v % 2 == 0 ? v : v - 1; }

    /** Where a blast from (x, z) with the given range goes. The grid is not changed; see {@link #apply}. */
    public Blast blast(int x, int z, int range) { return blast(x, z, range, false); }

    /** As above; with {@code pierce} a crate is destroyed but does not stop the flame. */
    public Blast blast(int x, int z, int range, boolean pierce) {
        List<int[]> flames = new ArrayList<>(), crates = new ArrayList<>();
        flames.add(new int[]{x, z});
        for (int[] dir : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
            for (int i = 1; i <= Math.max(1, range); i++) {
                int cx = x + dir[0] * i, cz = z + dir[1] * i;
                if (!inside(cx, cz)) break;
                Cell c = cells[cx][cz];
                if (c == Cell.PILLAR) break;
                flames.add(new int[]{cx, cz});
                if (c == Cell.CRATE) { crates.add(new int[]{cx, cz}); if (!pierce) break; }
            }
        }
        return new Blast(flames, crates);
    }

    /** The destroyed crates of a blast become empty cells. */
    public void apply(Blast blast) {
        for (int[] c : blast.crates()) if (inside(c[0], c[1])) cells[c[0]][c[1]] = Cell.EMPTY;
    }

    public int count(Cell kind) {
        int n = 0;
        for (int x = 0; x < width; x++) for (int z = 0; z < depth; z++) if (cells[x][z] == kind) n++;
        return n;
    }

    /** The weights used when the config names none: bomb and fire upgrades are the most common, shield and pierce the rarest. */
    public static final Map<String, Integer> DEFAULT_WEIGHTS = new LinkedHashMap<>();
    static {
        DEFAULT_WEIGHTS.put("bomb_up", 3);
        DEFAULT_WEIGHTS.put("fire_up", 3);
        DEFAULT_WEIGHTS.put("speed_up", 2);
        DEFAULT_WEIGHTS.put("shield", 1);
        DEFAULT_WEIGHTS.put("pierce", 1);
    }

    /**
     * The chance that a destroyed crate leaves a powerup: {@code base}, but after {@code pityAfter} crates in a row without one (per player)
     * it is certain, so a game never goes without powerups for long. pityAfter 0 = no guarantee.
     */
    public static double chanceWithPity(double base, int dryCrates, int pityAfter) {
        if (pityAfter > 0 && dryCrates >= pityAfter) return 1.0;
        return Math.max(0, Math.min(1, base));
    }

    /**
     * A random powerup by weight, or null: with probability {@code chance} one of the kinds in {@code weights} (name -> weight; kinds that are not
     * a powerup or have a weight of 0 are ignored). An empty or missing map means {@link #DEFAULT_WEIGHTS}.
     */
    public static Powerup rollWeighted(double chance, Map<String, Integer> weights, Random rnd) {
        if (chance <= 0 || rnd.nextDouble() >= chance) return null;
        Map<String, Integer> w = weights == null || weights.isEmpty() ? DEFAULT_WEIGHTS : weights;
        List<Powerup> kinds = new ArrayList<>();
        List<Integer> shares = new ArrayList<>();
        int total = 0;
        for (var e : w.entrySet()) {
            Powerup p = Powerup.parse(e.getKey());
            int share = e.getValue() == null ? 0 : e.getValue();
            if (p == null || share <= 0 || kinds.contains(p)) continue;
            kinds.add(p);
            shares.add(share);
            total += share;
        }
        if (kinds.isEmpty()) return rollWeighted(1.0, DEFAULT_WEIGHTS, rnd);          // a config with only unusable kinds still gives powerups
        int roll = rnd.nextInt(total);
        for (int i = 0; i < kinds.size(); i++) {
            roll -= shares.get(i);
            if (roll < 0) return kinds.get(i);
        }
        return kinds.get(kinds.size() - 1);
    }

    /** A random powerup, or null: with probability {@code chance} one of the {@code enabled} kinds (names that are not a kind are ignored). */
    public static Powerup rollPowerup(double chance, List<String> enabled, Random rnd) {
        if (chance <= 0 || enabled == null || rnd.nextDouble() >= chance) return null;
        List<Powerup> pool = new ArrayList<>();
        for (String s : enabled) { Powerup p = Powerup.parse(s); if (p != null && !pool.contains(p)) pool.add(p); }
        return pool.isEmpty() ? null : pool.get(rnd.nextInt(pool.size()));
    }
}
