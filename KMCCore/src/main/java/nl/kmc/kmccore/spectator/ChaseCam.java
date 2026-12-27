package nl.kmc.kmccore.spectator;

/**
 * The maths of the third-person follow camera for ghosts: where the camera floats behind (or around) the player who is followed, how
 * it eases towards that spot, and where it looks. Angles are Minecraft yaw/pitch in degrees (yaw 0 = south, 90 = west). No Bukkit, so it
 * is unit-testable.
 */
public final class ChaseCam {

    private ChaseCam() { }

    /** A camera position and the direction it looks in. */
    public record Pose(double x, double y, double z, float yaw, float pitch) {}

    public enum View {
        /** Behind the player, looking the way he looks. */
        CHASE,
        /** Slowly circling around him. */
        ORBIT;

        public static View parse(String s) {
            if (s == null) return null;
            try { return valueOf(s.trim().toUpperCase(java.util.Locale.ROOT)); } catch (IllegalArgumentException e) { return null; }
        }
    }

    /** The unit direction (x, z) a yaw looks in. */
    public static double[] direction(float yawDeg) {
        double r = Math.toRadians(yawDeg);
        return new double[]{-Math.sin(r), Math.cos(r)};
    }

    /** The camera yaw that looks from (cx, cz) at (tx, tz). */
    public static float yawTo(double cx, double cz, double tx, double tz) {
        return (float) Math.toDegrees(Math.atan2(-(tx - cx), tz - cz));
    }

    /** The pitch (positive looks down) that looks from height cy at a point at height ty, horizontal distance {@code flat} away. */
    public static float pitchTo(double cy, double ty, double flat) {
        return (float) Math.toDegrees(Math.atan2(cy - ty, Math.max(0.01, flat)));
    }

    /**
     * Where the camera wants to be for a player at (tx, ty, tz) looking with {@code targetYaw}. For CHASE it is {@code distance} behind him and
     * {@code height} above; for ORBIT it is on a circle around him at {@code orbitAngle} degrees from the direction he looks. The camera
     * looks at his chest.
     */
    public static Pose ideal(View view, double tx, double ty, double tz, float targetYaw, double distance, double height, double orbitAngle) {
        float angle = view == View.ORBIT ? (float) (targetYaw + orbitAngle) : targetYaw;
        double[] d = direction(angle);
        double cx = tx - d[0] * distance, cz = tz - d[1] * distance, cy = ty + height;
        float yaw = yawTo(cx, cz, tx, tz);
        float pitch = pitchTo(cy, ty + 1.2, distance);
        return new Pose(cx, cy, cz, yaw, pitch);
    }

    /** One step of easing from the current pose towards the wanted one: {@code alpha} 0 stays, 1 jumps; the angle takes the short way round. */
    public static Pose ease(Pose cur, Pose want, double alpha) {
        double a = Math.max(0, Math.min(1, alpha));
        float dy = wrap(want.yaw() - cur.yaw());
        return new Pose(cur.x() + (want.x() - cur.x()) * a, cur.y() + (want.y() - cur.y()) * a, cur.z() + (want.z() - cur.z()) * a,
                wrap((float) (cur.yaw() + dy * a)), (float) (cur.pitch() + (want.pitch() - cur.pitch()) * a));
    }

    /** An angle in -180..180. */
    public static float wrap(float deg) {
        float d = deg % 360f;
        if (d > 180f) d -= 360f;
        if (d < -180f) d += 360f;
        return d;
    }

    /** The farthest the camera may sit behind {@code from}: {@code wanted}, or less when a wall is in the way ({@code freeDistance} = distance to the first block, NaN = none). */
    public static double clearDistance(double wanted, double freeDistance) {
        if (Double.isNaN(freeDistance)) return wanted;
        return Math.max(0.6, Math.min(wanted, freeDistance - 0.4));
    }
}
