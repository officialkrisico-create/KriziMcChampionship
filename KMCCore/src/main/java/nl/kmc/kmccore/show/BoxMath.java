package nl.kmc.kmccore.show;

import org.joml.Quaternionf;
import org.joml.Vector3f;

/** Where the strips of the box around a player are while it closes. Pure mathematics: no server needed. */
final class BoxMath {

    /** Half the width of the box, its height, and how thick the walls are. */
    static final double HALF = 2.6, HIGH = 4.6, THICK = 0.12;
    /** Four walls, the floor and the lid. */
    static final int FACES = 6, FLOOR = 4, LID = 5;

    /** The middle (from the feet of the player), the turn and the size of one strip. */
    record Pose(Vector3f middle, Quaternionf turn, double sx, double sy, double sz) { }

    private BoxMath() { }

    /** 0..1 for one strip, when the whole box is at {@code k}: the strips follow each other, the lid comes last. */
    static double own(int face, int strip, int strips, double k) {
        double start = face == LID ? 0.35 : face == FLOOR ? 0 : 0.06 * face + 0.16 * strip / Math.max(1, strips);
        double t = Math.max(0, Math.min(1, (k - start) / (1 - 0.35)));
        return t * t * (3 - 2 * t);
    }

    /** Strip {@code strip} of a face when it is {@code t} on its way: 0 is away, 1 is closed. */
    static Pose pose(GameStyle.Move move, int face, int strip, int strips, double t) {
        double wide = 2 * HALF / strips, side = (strip + 0.5) * wide - HALF, away = 1 - t;
        if (face >= FLOOR) return flat(move, face == LID, strip, wide, side, t);
        Quaternionf wall = new Quaternionf().rotateY((float) (face * Math.PI / 2));
        double x = side, y = HIGH / 2, z = HALF, w = wide, h = HIGH;
        Quaternionf own = new Quaternionf();
        switch (move) {
            case FOLD -> {                                       // lies flat around the player and stands up, hinged at its foot
                own.rotateX((float) (away * Math.PI / 2));
                y = Math.cos(away * Math.PI / 2) * HIGH / 2;
                z = HALF + Math.sin(away * Math.PI / 2) * HIGH / 2;
            }
            case SLIDE -> { x += (strip % 2 == 0 ? 1 : -1) * away * 9; h *= Math.max(0.02, t); }
            case RISE -> { h = HIGH * Math.max(0.01, t); y = h / 2; }
            case BLINDS -> { own.rotateY((float) (away * Math.PI / 2)); h *= Math.max(0.02, Math.min(1, t * 2)); }
            case DROP -> { y += away * (10 + strip % 3 * 2); own.rotateZ((float) (away * (strip % 2 == 0 ? 0.9 : -0.9))); w *= Math.max(0.05, Math.min(1, t * 3)); }
            case SWIRL -> {
                wall.rotateY((float) (away * Math.PI * 1.2));
                z = HALF + away * 6;
                y += away * (strip % 2 == 0 ? 3 : -1.5);
                w *= Math.max(0.05, t);
                h *= Math.max(0.05, t);
            }
        }
        Vector3f m = wall.transform(new Vector3f((float) x, (float) y, (float) z));
        return new Pose(m, wall.mul(own), w + 0.02, h, THICK);
    }

    private static Pose flat(GameStyle.Move move, boolean lid, int strip, double wide, double side, double t) {
        double away = 1 - t, y = lid ? HIGH : -0.04, x = side, z = 0, long_ = 2 * HALF * Math.max(0.01, t);
        Quaternionf own = new Quaternionf();
        if (lid) switch (move) {
            case FOLD -> {                                       // hinged on the wall behind
                own.rotateX((float) (-away * Math.PI * 0.75));
                z = -HALF + Math.cos(away * Math.PI * 0.75) * HALF;
                y = HIGH + Math.sin(away * Math.PI * 0.75) * HALF;
                long_ = 2 * HALF * (t <= 0 ? 0.01 : 1);
            }
            case DROP -> { y += away * 12; long_ = 2 * HALF; if (t <= 0) long_ = 0.01; }
            case SWIRL -> { own.rotateY((float) (away * Math.PI)); y += away * 5; }
            case BLINDS -> { own.rotateZ((float) (away * Math.PI / 2)); long_ = 2 * HALF * (t <= 0 ? 0.01 : 1); }
            default -> z = (strip % 2 == 0 ? 1 : -1) * away * HALF;
        }
        return new Pose(new Vector3f((float) x, (float) y, (float) z), own, wide + 0.02, THICK, long_);
    }
}
