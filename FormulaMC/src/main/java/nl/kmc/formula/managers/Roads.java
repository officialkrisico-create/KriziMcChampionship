package nl.kmc.formula.managers;

/** The middle of the road of the circuits that are drawn from a list of bends, seen from above and from the middle of the circuit. */
public final class Roads {
    private Roads() { }
    public static double[][] zandvoort() { return Track.line(Zandvoort.BENDS); }
    public static double[][] mall() { return Track.line(Mall.BENDS); }
}
