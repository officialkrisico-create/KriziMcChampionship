package nl.kmc.core;

/**
 * A factor on every point award while a game is played as a series of rounds: three rounds of a game are together worth
 * one game, so each round pays a third. Set by the game when the series starts and cleared when it is over; the points
 * manager applies it to everything that is credited.
 */
public final class PointScale {

    private static volatile double factor = 1.0;

    private PointScale() { }

    public static void set(double f) { factor = f > 0 && f < 1 ? f : 1.0; }

    public static void clear() { factor = 1.0; }

    public static double factor() { return factor; }

    /** The scaled amount (at least 1 for a positive amount that is scaled down). */
    public static int apply(int amount) {
        if (amount <= 0 || factor >= 1.0) return amount;
        return Math.max(1, (int) Math.round(amount * factor));
    }
}
