package nl.kmc.game.api;

import java.util.Locale;
import java.util.Random;

/** The arithmetic behind {@link BotBehavior}: headings, steps, jump arcs and what a mode does. No Bukkit, so it can be unit-tested. */
public final class BotBrain {

    private BotBrain() { }

    /** What a bot does on its own. */
    public enum Mode {
        IDLE(false, false, false, false),
        WANDER(true, false, false, false),
        FOLLOW(true, false, false, false),
        JUMP(false, true, false, false),
        HIT(false, false, true, false),
        /** Walks around, jumps now and then and hits whoever is close. */
        CHAOS(true, true, true, false),
        /** As CHAOS, but ignores the edge of the platform (bots may walk off and fall). */
        REAL_CHAOS(true, true, true, true);

        public final boolean walks, jumps, hits, ignoresEdges;

        Mode(boolean walks, boolean jumps, boolean hits, boolean ignoresEdges) {
            this.walks = walks; this.jumps = jumps; this.hits = hits; this.ignoresEdges = ignoresEdges;
        }

        public static Mode parse(String s) {
            if (s == null) return null;
            try { return valueOf(s.trim().toUpperCase(Locale.ROOT).replace('-', '_')); }
            catch (IllegalArgumentException e) { return null; }
        }
    }

    /** Blocks a bot moves per step (a step is every {@link #STEP_TICKS} ticks): about 4.5 blocks a second, a normal sprint. */
    public static final double STEP_LENGTH = 0.45;
    public static final int STEP_TICKS = 2;
    /** Ticks a jump lasts, and how high it goes. */
    public static final int JUMP_TICKS = 12;
    public static final double JUMP_HEIGHT = 1.2;

    /** Height above the ground {@code t} ticks into a jump (0 before and after it): a smooth arc. */
    public static double jumpOffset(int t) {
        if (t <= 0 || t >= JUMP_TICKS) return 0;
        return JUMP_HEIGHT * Math.sin(Math.PI * t / JUMP_TICKS);
    }

    /** The new position after one step in direction {@code heading} (radians, 0 = +x). */
    public static double[] step(double x, double z, double heading, double length) {
        return new double[]{x + Math.cos(heading) * length, z + Math.sin(heading) * length};
    }

    /** Minecraft yaw (degrees) that looks in the direction (dx, dz). */
    public static float yawTo(double dx, double dz) {
        return (float) Math.toDegrees(Math.atan2(-dx, dz));
    }

    /** The heading (radians) that points from (x, z) to (tx, tz). */
    public static double headingTo(double x, double z, double tx, double tz) {
        return Math.atan2(tz - z, tx - x);
    }

    /** A wandering bot turns now and then: with chance {@code turnChance} per step it picks a new direction. */
    public static double wander(double heading, Random rnd, double turnChance) {
        return rnd.nextDouble() < turnChance ? rnd.nextDouble() * Math.PI * 2 : heading;
    }

    /** True when it is time for an action that happens every {@code every} ticks (with a per-bot offset, so bots do not act in lockstep). */
    public static boolean due(long tick, int every, int offset) {
        return every > 0 && (tick + offset) % every == 0;
    }
}
