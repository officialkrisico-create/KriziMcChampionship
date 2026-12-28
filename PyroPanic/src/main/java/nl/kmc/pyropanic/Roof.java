package nl.kmc.pyropanic;

import java.util.BitSet;

/** The tiles of the roof: a square around tile (0, 0). A set of tiles is a {@link BitSet} of {@link #index}. */
public final class Roof {

    private static final int W = 64;

    private Roof() { }

    public static int index(int x, int z) { return (x + W / 2) * W + z + W / 2; }
    public static int x(int index) { return index / W - W / 2; }
    public static int z(int index) { return index % W - W / 2; }

    /** All tiles of a roof with this many tiles on each side of the middle (12 = 25x25). */
    public static BitSet all(int half) {
        BitSet b = new BitSet();
        for (int x = -half; x <= half; x++) b.set(index(x, -half), index(x, half) + 1);
        return b;
    }

    /** The outer rings that fall when the roof goes from one size to a smaller one. */
    public static BitSet between(int half, int smaller) { BitSet b = all(half); b.andNot(all(smaller)); return b; }

    public static BitSet minus(BitSet a, BitSet b) { BitSet c = (BitSet) a.clone(); c.andNot(b); return c; }
}
