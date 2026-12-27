package nl.kmc.hitw.wall;

/**
 * A solid rectangle of a wall in the wall's own 2-D plane: {@code u} runs sideways across the wall
 * (left → right), {@code y} runs upward from the platform surface. A wall is a list of these;
 * everything not covered by a rectangle is open air a player can pass through.
 *
 * <p>Optional extras: {@code s0..s1} is the rectangle's depth range along the wall's travel direction relative to the middle of the wall
 * (NaN = the whole thickness of the wall; a tunnel is made of slices with their own ranges), {@code material} draws just this rectangle in
 * another block, and {@code gate} makes it a team gate: it only blocks players who are NOT in that team.
 */
public record Rect(double u0, double u1, double y0, double y1, double s0, double s1, String material, String gate) {

    public Rect(double u0, double u1, double y0, double y1) { this(u0, u1, y0, y1, Double.NaN, Double.NaN, null, null); }

    public double width()  { return u1 - u0; }
    public double height() { return y1 - y0; }

    public boolean hasDepth() { return !Double.isNaN(s0) && !Double.isNaN(s1); }

    /** The same rectangle with its own depth range. */
    public Rect depth(double from, double to) { return new Rect(u0, u1, y0, y1, from, to, material, gate); }

    public Rect with(String material, String gate) { return new Rect(u0, u1, y0, y1, s0, s1, material, gate); }

    public Rect withU(double a, double b) { return new Rect(a, b, y0, y1, s0, s1, material, gate); }
}
