package nl.kmc.kmccore.host;

import java.util.List;

/**
 * Finds a place in an arena where the host can stand while he presents the game: solid floor under his feet, room
 * above his head, close to where the players are, turned towards them. Pure logic on a tiny terrain interface, so it is
 * tested without a server.
 */
final class HostStageSpot {

    /** What the search needs to know about the world. */
    interface Terrain {
        boolean solid(int x, int y, int z);

        boolean passable(int x, int y, int z);
    }

    /** A standing position (feet) and the direction to look in (degrees, Minecraft yaw). */
    record Spot(double x, double y, double z, float yaw) { }

    private static final double[] RINGS = {0, 3, 5, 7, 9, 12};

    private HostStageSpot() { }

    /**
     * @param centres  places to search around, in order of preference (the arena centre, then where the players stand)
     * @param lookX/lookZ  what the host faces (the middle of the players)
     * @param floorY   the Y to search around (the players' feet): the floor is looked for from 4 above to 8 below it
     */
    static Spot find(Terrain t, List<double[]> centres, double lookX, double lookZ, double floorY) {
        for (double[] c : centres) {
            for (double r : RINGS) {
                int steps = r == 0 ? 1 : 8;
                for (int i = 0; i < steps; i++) {
                    double a = i * Math.PI * 2 / steps;
                    double x = c[0] + Math.cos(a) * r, z = c[1] + Math.sin(a) * r;
                    Double y = floor(t, (int) Math.floor(x), (int) Math.floor(z), floorY);
                    if (y == null) continue;
                    return new Spot(Math.floor(x) + 0.5, y, Math.floor(z) + 0.5, yawTo(Math.floor(x) + 0.5, Math.floor(z) + 0.5, lookX, lookZ));
                }
            }
        }
        return null;
    }

    /** The Y of a free standing place in this column near {@code aroundY}, or null. Prefers the one closest to it. */
    static Double floor(Terrain t, int x, int z, double aroundY) {
        int mid = (int) Math.floor(aroundY);
        for (int d = 0; d <= 12; d++) {
            for (int sign : d == 0 ? new int[]{1} : new int[]{1, -1}) {
                int y = mid + d * sign;
                if (y < mid - 8 || y > mid + 4) continue;
                if (t.solid(x, y - 1, z) && t.passable(x, y, z) && t.passable(x, y + 1, z)) return (double) y;
            }
        }
        return null;
    }

    /** Minecraft yaw for looking from (x,z) towards (tx,tz): 0 = south, 90 = west. */
    static float yawTo(double x, double z, double tx, double tz) {
        double dx = tx - x, dz = tz - z;
        if (Math.abs(dx) < 1.0E-6 && Math.abs(dz) < 1.0E-6) return 0f;
        return (float) Math.toDegrees(Math.atan2(-dx, dz));
    }
}
