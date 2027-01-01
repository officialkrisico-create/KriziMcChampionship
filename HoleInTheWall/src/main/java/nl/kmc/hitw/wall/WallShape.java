package nl.kmc.hitw.wall;

import java.util.List;

/**
 * The finished cross-section of one wall.
 *
 * @param typeId      which {@link WallTypeDef} produced it (e.g. {@code "NORMAL"})
 * @param displayName shown on the scoreboard / titles ("Next Wall: FAST")
 * @param material    block used to draw the wall (a Bukkit material name — kept as text so this
 *                    class stays free of server classes)
 * @param solids      the solid rectangles (see {@link Rect}); for a moving wall the shape at the start
 * @param halfWidth   half the wall's total width; the wall spans {@code u ∈ [-halfWidth, +halfWidth]}
 * @param thickness   depth of the wall along its travel direction (the whole depth for a tunnel)
 * @param speedMult   how much faster/slower than the round's current wall speed this wall moves
 * @param gapCenter   sideways centre of the main gap, or {@link Double#NaN} if the wall has none
 *                    (low/high bars) — used to keep consecutive gaps reachable
 * @param motion      how the solids change while the wall travels, or null for a fixed wall
 * @param visibility  when the wall is drawn (null = always); it is solid even when it is not drawn
 */
public record WallShape(String typeId, String displayName, String material, List<Rect> solids,
                        double halfWidth, double thickness, double speedMult, double gapCenter,
                        WallMotion motion, WallVisibility visibility) {

    public WallShape(String typeId, String displayName, String material, List<Rect> solids,
                     double halfWidth, double thickness, double speedMult, double gapCenter, WallMotion motion) {
        this(typeId, displayName, material, solids, halfWidth, thickness, speedMult, gapCenter, motion, null);
    }

    public WallShape(String typeId, String displayName, String material, List<Rect> solids,
                     double halfWidth, double thickness, double speedMult, double gapCenter) {
        this(typeId, displayName, material, solids, halfWidth, thickness, speedMult, gapCenter, null, null);
    }

    public boolean hasGap() { return !Double.isNaN(gapCenter); }

    /** The solids when the wall is at distance {@code s}. */
    public List<Rect> solidsAt(double s) { return motion == null ? solids : motion.solids(s); }

    public List<Rect> solidsForSolver(double s) { return motion == null ? solids : motion.solidsForSolver(s); }

    /** Speed multiplier of the shape itself at distance {@code s}. */
    public double speedAt(double s) { return motion == null ? 1.0 : motion.speed(s); }

    /** Is the wall drawn at distance {@code s}, {@code age} seconds after it appeared? */
    public boolean visibleAt(double s, double age) { return visibility == null || visibility.visible(s, age); }

    /** The same shape with another visibility. */
    public WallShape withVisibility(WallVisibility v) {
        return new WallShape(typeId, displayName, material, solids, halfWidth, thickness, speedMult, gapCenter, motion, v);
    }

    /**
     * How many separate openings there are between {@code -reach} and {@code reach} at walking height when the wall is at distance {@code s}.
     * 0 = you have to jump over it or duck under it.
     */
    public int openings(double s, double reach) {
        int n = 0;
        boolean free = false;
        for (double u = -reach; u <= reach; u += 0.25) {
            boolean solid = false;
            for (Rect r : solidsAt(s)) if (r.width() > 1e-6 && u >= r.u0() && u <= r.u1() && r.y0() < 1.5 && r.y1() > 0.5) { solid = true; break; }
            if (!solid && !free) n++;
            free = !solid;
        }
        return n;
    }

    /** Highest point of any solid, above the platform surface — used to size displays/clearing. */
    public double maxHeight() {
        double h = 0;
        for (Rect r : solids) h = Math.max(h, r.y1());
        return h;
    }
}
