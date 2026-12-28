package nl.kmc.adventure.models;

/** The kick a launch pad gives: forward in the direction the player looks (flat) and up. Pure maths, no Minecraft types. */
public final class Launch {

    private Launch() { }

    /**
     * The velocity {x, y, z} for a player with the given yaw (Minecraft: 0 = south/+z, 90 = west/-x, -90 = east/+x).
     * {@code forward} is the horizontal speed, {@code up} the vertical one.
     */
    public static double[] velocity(float yawDegrees, double forward, double up) {
        double yaw = Math.toRadians(yawDegrees);
        return new double[]{-Math.sin(yaw) * forward, up, Math.cos(yaw) * forward};
    }
}
