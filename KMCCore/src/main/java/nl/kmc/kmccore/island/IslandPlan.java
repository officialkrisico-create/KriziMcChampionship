package nl.kmc.kmccore.island;

/**
 * The shape of the KMC island, without a server: how high the ground is everywhere and where everything stands. From north to south: the stage,
 * the plaza, a lagoon with a boardwalk, the clearing of the rules, the jungle path, the meadow where the teams meet, and the beach of the crash.
 * x is from west to east, z from north to south; people walk on {@link #FEET}.
 */
public final class IslandPlan {

    /** The top layer of water round the island, the top block of the land, and the height people stand at on it. */
    public static final int SEA = 62, GROUND = 65, FEET = 66;
    public static final int WEST = -112, EAST = 112, NORTH = -136, SOUTH = 206;

    /** A place to stand: x, height of the feet, z and the direction somebody looks there. */
    public record Spot(double x, double y, double z, float yaw) { }

    private IslandPlan() { }

    // ── Places ────────────────────────────────────────────────────────────────

    public static final Spot STAGE = new Spot(0.5, FEET, -39.5, 0), LOBBY = new Spot(0.5, FEET, -8.5, 180), CLOCK = new Spot(28.5, FEET + 5, -46.5, 35);
    public static final int TEAMS = 8, MONUMENTS = 18;
    public static final double MEET_Z = 104.5, RULES_Z = 59.5;
    /** The lagoon: half its width, and from where to where it runs. */
    static final int LAGOON = 24, LAGOON_FROM = 7, LAGOON_TO = 46;
    /** Where the host walks with his torch. */
    public static final Spot[] PATH = {at(0.5, 96.5), at(-8.5, 89.5), at(8.5, 80.5), at(0.5, 72.5), at(0.5, 50.5)};

    private static Spot at(double x, double z) { return new Spot(x, FEET, z, 180); }

    /** A camp looks at the plaza. */
    public static Spot camp(int i) { boolean west = i < 4; return new Spot(west ? -37.5 : 38.5, FEET, -27.5 + (i % 4) * 16, west ? -90 : 90); }

    /** On both sides of the boardwalk, looking at it; from the plaza to the south. */
    public static Spot monument(int i) { boolean west = i % 2 == 0; return new Spot(west ? -7.5 : 8.5, GROUND, 10.5 + (i / 2) * 4, west ? -90 : 90); }

    /** Where a team gathers after the crash: a ring on the meadow. */
    public static Spot meet(int i) { double a = Math.PI * 2 * (i + 0.5) / TEAMS; return new Spot(0.5 + Math.sin(a) * 14, FEET, MEET_Z - Math.cos(a) * 11, (float) Math.toDegrees(a)); }

    /** The plate of a team for the start, in an arc in front of the stage. */
    public static Spot plate(int i) { double x = (i - (TEAMS - 1) / 2.0) * 6; return new Spot(0.5 + x, FEET, -7.5 - x * x * 0.012, 180); }

    /** Somebody wakes up here after the crash. */
    public static Spot wake(int i) { int row = i / 12; double x = (i % 12 - 5.5) * 3.2 + (row % 2) * 1.6; double z = 121.5 + (row % 3) * 2.6; return new Spot(0.5 + x, top((int) Math.floor(0.5 + x), (int) Math.floor(z)) + 1, z, (i * 73) % 360); }

    // ── The ground ────────────────────────────────────────────────────────────

    private static double noise(double x, double z) { return Math.sin(x * 0.11 + z * 0.05) + Math.sin(z * 0.13 - x * 0.07 + 1.3) + 0.6 * Math.sin(x * 0.31 + 2) * Math.sin(z * 0.27); }

    /** How far inland this is (below 0 = in the sea). */
    public static double inland(int x, int z) {
        double half = z < -40 ? 54 - (-40 - z) * 0.55 : z < 50 ? 54 : z < 74 ? 54 - (z - 50) * 0.65 : 38.4;
        double side = half - Math.abs(x), north = z + 66, south = (140 - z) * 0.6;
        double round = Math.min(Math.min(side, north), south);
        if (side < 18 && south < 18) round = 18 - Math.hypot(18 - side, 18 - south);           // round corners
        if (side < 18 && north < 18) round = 18 - Math.hypot(18 - side, 18 - north);
        return round + noise(x, z) * 0.8;
    }

    public static boolean lagoon(int x, int z) { return pool(x, z) <= 7; }

    private static double pool(int x, int z) {
        int dx = Math.abs(x) - (LAGOON - 7), m = (LAGOON_FROM + LAGOON_TO) / 2, dz = Math.abs(z - m) - ((LAGOON_TO - LAGOON_FROM) / 2 - 7);
        return Math.hypot(Math.max(0, dx), Math.max(0, dz));
    }

    public static boolean boardwalk(int x, int z) { return Math.abs(x) <= 2 && z >= LAGOON_FROM - 2 && z <= LAGOON_TO + 2; }

    /** Distance to the line the host walks, in the jungle. */
    public static double toPath(double x, double z) {
        double best = 1e9;
        for (int i = 0; i + 1 < PATH.length; i++) {
            Spot a = PATH[i], b = PATH[i + 1];
            double vx = b.x - a.x, vz = b.z - a.z, t = Math.max(0, Math.min(1, ((x - a.x) * vx + (z - a.z) * vz) / (vx * vx + vz * vz)));
            best = Math.min(best, Math.hypot(x - a.x - vx * t, z - a.z - vz * t));
        }
        return best;
    }

    /** The highest block of the ground; water and the boardwalk are not ground. */
    public static int top(int x, int z) {
        double pool = pool(x, z);
        if (pool <= 7) return GROUND - 1 - Math.min(5, (int) (7 - pool));                                // shallow at the edge, so everybody can walk out
        double e = inland(x, z);
        if (e < -8) return SEA - 3;
        if (e < 10) return Math.min(GROUND, (int) Math.round(SEA - 3 + (e + 8) / 18 * (GROUND - SEA + 3)));
        double hill = 0;
        if (z > 72 && z < 98) hill = Math.min((toPath(x, z) - 7) * 0.5, Math.min(z - 72, 91 - z) * 0.9);                                      // the jungle lies between hills
        else if (Math.abs(x) > 46 && z > -40 && z < 50) hill = (Math.abs(x) - 46) * 0.4;
        return GROUND + (int) Math.round(Math.max(0, Math.min(hill, Math.min(7, (e - 9) * 0.6))));
    }

    /** True where nothing may grow: where people walk, where things stand and where the camera looks. */
    public static boolean open(int x, int z) {
        if (z < -56 || Math.abs(x) < 45 && z < LAGOON_TO + 4) return true;
        if (z < 72) return Math.hypot(x, z - RULES_Z) < 15;
        if (z < 98) return toPath(x, z) < 4;
        return z < 118 ? Math.hypot(x / 1.3, z - MEET_Z) < 18 : Math.abs(x) < 46;
    }
}
