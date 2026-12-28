package nl.kmc.hitw.wall;

import java.util.Arrays;
import java.util.List;

/**
 * Proves whether a player can still survive the walls that are on their way: a search over everything he can do
 * (walk, sneak, jump, charge and jump high) tick by tick, against the same geometry {@link WallCollision} uses.
 *
 * <p>The player is assumed to choose one depth to stand at and from then on to only move sideways, and to need a moment before he reacts. A real player can do more than that, so "possible" here is
 * possible in the game too.
 */
public final class WallSolver {

    /** One wall on its way. {@code factor} is its speed relative to the round's wall speed. */
    public record Incoming(WallShape shape, double s, double factor) { }

    /**
     * What a player can do.
     *
     * @param sprint      sideways speed in blocks per second
     * @param body        radius of the player
     * @param chargeTicks ticks of sneaking for a charged jump, 0 = there is none
     * @param chargeBoost extra take-off speed of the charged jump (0.1 per level of Jump Boost)
     */
    public record Skill(double sprint, int reactionTicks, double body, double standHeight, double sneakHeight,
                        int chargeTicks, double chargeBoost) { }

    private static final double V_EPS = 0.02;
    private static final int MAX_TICKS = 600;
    /** Steps along the travel direction a player may take first. */
    private static final double[] STEPS = {0, -2, 2, -4, 4};

    private final Skill skill;
    private final double cell;
    private final double[] jump, highJump;

    public WallSolver(Skill skill) {
        this.skill = skill;
        this.cell = Math.max(0.05, skill.sprint() / 20);
        this.jump = arc(0.42);
        this.highJump = skill.chargeTicks() > 0 ? arc(0.42 + skill.chargeBoost()) : new double[0];
    }

    /** Heights of a jump, tick by tick, with the movement rules of the game. */
    static double[] arc(double v) {
        double[] y = new double[80];
        int n = 0;
        double h = 0;
        while (n < y.length) {
            h += v;
            if (h <= 0) break;
            y[n++] = h;
            v = (v - 0.08) * 0.98;
        }
        return Arrays.copyOf(y, n);
    }

    /** From where a player at distance {@code s} from the centre survives. */
    public final class Answer {
        private final long[] ok;
        private final int n;
        private Answer(long[] ok, int n) { this.ok = ok; this.n = n; }

        public boolean from(double u) {
            int i = (int) Math.round(u / cell) + n;
            i = Math.max(0, Math.min(2 * n, i));
            return (ok[i >> 6] >>> (i & 63) & 1) != 0;
        }

        public boolean anywhere() { for (long l : ok) if (l != 0) return true; return false; }
    }

    /**
     * @param baseSpeed the round's wall speed, blocks per second
     * @param s         the player's distance from the centre along the travel direction
     * @param edge      how far sideways the platform reaches from there
     * @param team      his team (gates of his own team are open), may be null
     */
    public Answer solve(List<Incoming> walls, double baseSpeed, double s, double edge, String team) {
        return solve(walls, baseSpeed, s, edge, team, 0);
    }

    /** Can he survive from ({@code s}, {@code u})? He may first step towards the wall or away from it, which costs him that time. */
    public boolean survives(List<Incoming> walls, double baseSpeed, double s, double u, double radius, String team) {
        for (double step : STEPS) {
            double to = s + step;
            if (Math.abs(to) > radius - 1) continue;
            double edge = edge(radius, to);
            if (Math.abs(u) <= edge + 1 && solve(walls, baseSpeed, to, edge, team, (int) Math.ceil(Math.abs(step) / cell)).from(u)) return true;
        }
        return false;
    }

    /** How far sideways the platform reaches at distance {@code s} from the middle. */
    public static double edge(double radius, double s) { return Math.max(1, Math.sqrt(Math.max(0, radius * radius - s * s)) - 0.5); }

    private Answer solve(List<Incoming> walls, double baseSpeed, double s, double edge, String team, int late) {
        int n = Math.max(1, (int) Math.floor(edge / cell));
        int words = (2 * n + 1 + 63) >> 6;
        long[] all = new long[words];
        range(all, 0, 2 * n);

        // Where every wall is at every tick, until all of them are past the player.
        double[][] at = new double[walls.size()][];
        int ticks = 1;
        for (int w = 0; w < at.length; w++) {
            Incoming in = walls.get(w);
            double past = s - in.shape().thickness() / 2 - skill.body() - 0.5, pos = in.s();
            double[] p = new double[MAX_TICKS + 1];
            int t = 0;
            boolean behind = false;
            for (; t <= MAX_TICKS && !behind; t++) {               // up to and including the first tick it is past him
                p[t] = pos;
                behind = pos <= past;
                pos -= baseSpeed * in.factor() * in.shape().speedAt(pos) * 0.05;
            }
            at[w] = Arrays.copyOf(p, t);
            ticks = Math.max(ticks, t);
        }

        int charge = skill.chargeTicks();
        long[] stand = all.clone(), charged = all.clone();
        long[][] sneak = fill(Math.max(1, charge), all), air = fill(jump.length, all), high = fill(highJump.length, all);

        for (int t = ticks - 1; t >= 0; t--) {
            long[] freeStand = free(walls, at, t, 0, skill.standHeight(), s, n, all, team);
            long[] freeSneak = free(walls, at, t, 0, skill.sneakHeight(), s, n, all, team);
            boolean frozen = t < skill.reactionTicks() + late;

            long[][] air2 = new long[air.length][], high2 = new long[high.length][], sneak2 = new long[sneak.length][];
            for (int k = 0; k < air.length; k++)
                air2[k] = and(spread(k + 1 < air.length ? air[k + 1] : stand, all), free(walls, at, t, jump[k], skill.standHeight(), s, n, all, team));
            for (int k = 0; k < high.length; k++)
                high2[k] = and(spread(k + 1 < high.length ? high[k + 1] : stand, all), free(walls, at, t, highJump[k], skill.standHeight(), s, n, all, team));
            for (int k = 0; k < sneak.length; k++) {
                long[] next = k + 1 < sneak.length ? sneak[k + 1] : or(sneak[k], charge > 0 ? charged : stand);
                sneak2[k] = and(or(next, stand), freeSneak);
            }
            long[] charged2 = charge > 0 ? and(or(or(spread(charged, all), spread(high[0], all)), sneak[sneak.length - 1]), freeStand) : charged;
            long[] stand2 = frozen ? and(stand, freeStand)
                    : and(or(or(spread(stand, all), spread(air[0], all)), sneak[0]), freeStand);
            stand = stand2; charged = charged2; sneak = sneak2; air = air2; high = high2;
        }
        return new Answer(stand, n);
    }

    /** The sideways cells where a player with his feet at {@code y} is not in a wall at tick {@code t}. */
    private long[] free(List<Incoming> walls, double[][] at, int t, double y, double height, double s, int n, long[] all, String team) {
        long[] hit = null;
        for (int w = 0; w < at.length; w++) {
            if (t >= at[w].length) continue;
            // everything the wall passes during this tick, so a fast wall cannot skip a player
            double ws = at[w][t], end = t + 1 < at[w].length ? at[w][t + 1] : ws, half = walls.get(w).shape().thickness() / 2;
            if (s - ws - half >= skill.body() || end - half - s >= skill.body()) continue;
            for (Rect r : walls.get(w).shape().solidsForSolver(ws)) {
                if (r.width() <= 1e-6 || r.gate() != null && r.gate().equals(team)) continue;
                if (y + height <= r.y0() + V_EPS || y >= r.y1() - V_EPS) continue;
                double lo = r.hasDepth() ? end + r.s0() : end - half, hi = r.hasDepth() ? ws + r.s1() : ws + half;
                double ds = Math.max(Math.max(lo - s, s - hi), 0);
                if (ds >= skill.body()) continue;
                double side = Math.sqrt(skill.body() * skill.body() - ds * ds);
                int a = (int) Math.ceil((r.u0() - side) / cell) + n, b = (int) Math.floor((r.u1() + side) / cell) + n;
                if (b < 0 || a > 2 * n || a > b) continue;
                if (hit == null) hit = new long[all.length];
                range(hit, Math.max(0, a), Math.min(2 * n, b));
            }
        }
        if (hit == null) return all;
        long[] out = new long[all.length];
        for (int i = 0; i < out.length; i++) out[i] = all[i] & ~hit[i];
        return out;
    }

    // ── Rows of cells as bits ────────────────────────────────────────────────

    private static long[][] fill(int count, long[] value) {
        long[][] out = new long[count][];
        Arrays.fill(out, value);
        return out;
    }

    private static void range(long[] bits, int from, int to) {
        for (int i = from; i <= to; ) {
            int word = i >> 6, end = Math.min(to, (word << 6) + 63);
            bits[word] |= (-1L >>> (63 - (end - i))) << (i & 63);
            i = end + 1;
        }
    }

    private static long[] and(long[] a, long[] b) {
        long[] o = new long[a.length];
        for (int i = 0; i < o.length; i++) o[i] = a[i] & b[i];
        return o;
    }

    private static long[] or(long[] a, long[] b) {
        long[] o = new long[a.length];
        for (int i = 0; i < o.length; i++) o[i] = a[i] | b[i];
        return o;
    }

    /** The cells from which one step (or none) brings you into {@code a}. */
    private static long[] spread(long[] a, long[] all) {
        long[] o = new long[a.length];
        for (int i = 0; i < o.length; i++) {
            long up = a[i] << 1 | (i > 0 ? a[i - 1] >>> 63 : 0);
            long down = a[i] >>> 1 | (i + 1 < a.length ? a[i + 1] << 63 : 0);
            o[i] = (a[i] | up | down) & all[i];
        }
        return o;
    }
}
