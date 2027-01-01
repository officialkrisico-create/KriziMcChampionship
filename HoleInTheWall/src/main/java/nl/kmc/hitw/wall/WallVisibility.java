package nl.kmc.hitw.wall;

/** When a wall is drawn: a mist wall only shows when it is close, a flickering wall blinks. Collision never depends on this. */
@FunctionalInterface
public interface WallVisibility {
    /** @param s distance to the centre, @param age seconds since the wall appeared */
    boolean visible(double s, double age);
}
