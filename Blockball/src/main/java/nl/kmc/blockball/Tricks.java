package nl.kmc.blockball;

/** Which trick a click becomes, and what it does with the ball. No Bukkit, so it is unit-testable. */
public final class Tricks {

    private Tricks() { }

    public enum Trick { NONE, KICK, PASS, LOB, HEADER, OVERHEAD, HEEL }

    /**
     * @param kick   left-click (false = right-click)
     * @param height how high the middle of the ball is above his feet
     * @param air    he is off the ground
     * @param pitch  where he looks: below zero is up
     * @param behind the ball is behind him
     */
    public static Trick pick(boolean kick, double height, boolean air, float pitch, boolean behind) {
        if (kick && air && height >= 1.2 && pitch <= -30) return Trick.OVERHEAD;
        if (behind) return height < 1.3 ? Trick.HEEL : Trick.NONE;
        if (kick && height >= 1.45) return Trick.HEADER;
        if (!kick && pitch <= -20) return Trick.LOB;
        return kick ? Trick.KICK : Trick.PASS;
    }

    /** A header goes where you look, also down. */
    public static double headerLift(float pitch) { return Math.max(-8, Math.min(7, -pitch / 90.0 * 12)); }

    /**
     * The curl of a shot, above zero to the right: from a flick of the camera and from walking sideways while you shoot.
     *
     * @param turn   how fast he was turning, in degrees, to the right above zero
     * @param strafe -1 walking to the left, 1 to the right
     */
    public static double curl(double turn, int strafe, double perDegree, double perStrafe, double deadZone) {
        double c = turn * perDegree + strafe * perStrafe;
        return Math.abs(c) < deadZone ? 0 : c;
    }
}
