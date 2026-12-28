package nl.kmc.pyropanic;

import java.util.BitSet;

/** One attack: the tiles are shown at {@code show} and hit at {@code hit} (ticks from the start of the wave). A fake one never hits. */
public record Impact(int show, int hit, Pattern pattern, Pattern.Shape shape, boolean fake) {
    public BitSet tiles() { return shape.tiles; }
}
