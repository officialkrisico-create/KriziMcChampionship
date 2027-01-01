package nl.kmc.kmccore.presentation.opening.crash;

import java.util.ArrayList;
import java.util.List;

/** The sums of the crash opening, without a server: who sits where, and who is hit by the beam. */
public final class CrashPlan {

    /** Seats next to each other: two, the aisle, two. */
    public static final int ABREAST = 4;
    private static final double[] SEAT_X = {-1.95, -1.05, 1.05, 1.95};

    private CrashPlan() { }

    static double seatX(int seat) { return SEAT_X[seat % ABREAST]; }

    /** The seat of everybody, as a number: every group starts on a new row, so teams sit together. {@code sizes} = the size of every group. */
    static List<Integer> seats(List<Integer> sizes) {
        List<Integer> out = new ArrayList<>();
        int row = 0;
        for (int n : sizes) {
            for (int i = 0; i < n; i++) out.add(row * ABREAST + i);
            row += (n + ABREAST - 1) / ABREAST;
        }
        return out;
    }

    static int rows(List<Integer> sizes) { int r = 0; for (int n : sizes) r += (n + ABREAST - 1) / ABREAST; return Math.max(6, r); }

    /** Whether an arm that turned from {@code before} to {@code now} (radians, forward) went over somebody at angle {@code at}. */
    static boolean swept(double before, double now, double at) {
        double turn = Math.PI * 2, step = now - before, to = ((at - before) % turn + turn) % turn;
        return to > 0 && to <= step;
    }

    /** An arrow that points from somebody who looks at {@code yaw} to something (dx, dz) further on. */
    static String arrow(float yaw, double dx, double dz) {
        double to = Math.toDegrees(Math.atan2(-dx, dz)), d = ((to - yaw) % 360 + 360 + 22.5) % 360;
        return new String[]{"⬆", "⬈", "➡", "⬊", "⬇", "⬋", "⬅", "⬉"}[(int) (d / 45)];
    }
}
