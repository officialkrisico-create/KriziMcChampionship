package nl.kmc.hitw.wall;

import java.util.List;

/**
 * A wall that changes while it travels (a gap that slides, shrinks or flaps; a ceiling that falls): the solids as a function of the wall's
 * distance {@code s} from the arena centre. It always returns the same number of rectangles in the same order as the shape's base list
 * (a rectangle that is gone just gets no width), so the drawn displays can be reused.
 */
public interface WallMotion {

    List<Rect> solids(double s);

    /** The solids as a player who does everything right will meet them (see {@link WallSolver}). */
    default List<Rect> solidsForSolver(double s) { return solids(s); }

    /** Multiplier on the wall's speed at distance {@code s} (a wall that creeps and then rushes). */
    default double speed(double s) { return 1.0; }
}
