package nl.kmc.skybound;

/** The time of the moving obstacles: it runs on, and it can slow down and run the other way. No Bukkit. */
final class Flow {

    /** How much the speed changes per step: from forwards to backwards takes two seconds. */
    static final double TURN = 0.1;

    /** The time one step ago, now, and one step ahead. */
    double was, now, next;
    private double speed = 1;
    private int want = 1;

    void reset(int step) { was = now = 0; speed = want = 1; next = step; }

    void step(int step) {
        was = now;
        now = next;
        speed += Math.max(-TURN, Math.min(TURN, want - speed));
        next = now + speed * step;
    }

    void turn() { want = -want; }

    /** The way it runs now: 1 or -1. */
    int way() { return speed < 0 ? -1 : 1; }
}
