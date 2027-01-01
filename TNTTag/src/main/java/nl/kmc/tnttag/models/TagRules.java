package nl.kmc.tnttag.models;

import java.util.Collection;
import java.util.function.ToDoubleFunction;

/** The rules of passing the bomb, counted in game ticks (a paused game does not use up anybody's protection). */
public final class TagRules {

    public enum Result { OK, INVALID, HOLD, IMMUNE, SHIELD }

    private TagRules() { }

    /** May {@code from} pass the bomb to {@code to} now? {@code holdTicks} = how long you keep a bomb at least. */
    public static Result check(PlayerState from, PlayerState to, long now, int holdTicks) {
        if (from == null || to == null || from == to) return Result.INVALID;
        if (!from.isIt() || !from.isAlive() || to.isIt() || !to.isAlive()) return Result.INVALID;
        if (now - from.getBombSince() < holdTicks) return Result.HOLD;
        if (to.isImmune(now)) return Result.IMMUNE;
        return to.isShielded() ? Result.SHIELD : Result.OK;
    }

    /**
     * How long somebody who passed the bomb cannot get one back. Never more than half of what is left of the round:
     * the new holder can always still do something about it.
     */
    public static int immunityTicks(double seconds, int secondsLeft) {
        return (int) Math.round(Math.max(0, Math.min(seconds, secondsLeft / 2.0)) * 20);
    }

    /** Extra points for a late pass: {@code bonus} within the window, {@code last} in the final second. */
    public static int clutchBonus(int secondsLeft, int window, int bonus, int last) {
        if (secondsLeft <= 1) return last;
        return secondsLeft <= window ? bonus : 0;
    }

    /** How many ticks there are between two heartbeats of somebody this far from the nearest bomb; 0 is silence. */
    public static int heartbeat(double distance) {
        return distance < 4 ? 6 : distance < 8 ? 10 : distance < 13 ? 16 : distance < 20 ? 26 : 0;
    }

    /** The closest one within {@code range}, or null. */
    public static <T> T nearest(Collection<T> all, ToDoubleFunction<T> distance, double range) {
        T best = null;
        double bestD = range;
        for (T t : all) {
            double d = distance.applyAsDouble(t);
            if (d <= bestD) { bestD = d; best = t; }
        }
        return best;
    }
}
