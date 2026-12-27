package nl.kmc.hitw.wall;

/** When a wall is drawn: a mist wall only shows when it is close, a flickering wall blinks. Collision never depends on this. */
@FunctionalInterface
public interface WallVisibility {
    boolean visible(double s);
}
