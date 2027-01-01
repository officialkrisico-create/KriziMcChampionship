package nl.kmc.spleef.managers;

/** The arithmetic of a floor that turns round its middle. {@code there[x][z]}: is there floor in this cell. No Bukkit. */
final class Turn {

    final int wide, deep;
    final double angle;
    private final boolean[][] there;

    /** A square floor turns a quarter; any other one turns half, so that it always fits again. */
    Turn(boolean[][] there) {
        this.there = there;
        wide = there.length;
        deep = there[0].length;
        angle = wide == deep ? Math.PI / 2 : Math.PI;
    }

    /** Slow at the start and at the end; {@code t} from 0 to 1. */
    double at(double t) { double k = Math.max(0, Math.min(1, t)); return angle * k * k * (3 - 2 * k); }

    /** Is there floor above the middle of this cell, when it has turned this far? The cell may lie outside the floor. */
    boolean covers(int x, int z, double turned) {
        double px = x + 0.5 - wide / 2.0, pz = z + 0.5 - deep / 2.0, c = Math.cos(turned), s = Math.sin(turned);
        int ox = (int) Math.floor(px * c + pz * s + wide / 2.0 + 1e-9), oz = (int) Math.floor(-px * s + pz * c + deep / 2.0 + 1e-9);
        return ox >= 0 && oz >= 0 && ox < wide && oz < deep && there[ox][oz];
    }

    /** Where a cell ends: {x, z}. */
    int[] end(int x, int z) { return wide == deep ? new int[]{wide - 1 - z, x} : new int[]{wide - 1 - x, deep - 1 - z}; }

    /** How far outside the floor its corners come. */
    int margin() { return (int) Math.ceil((Math.hypot(wide, deep) - Math.min(wide, deep)) / 2); }
}
