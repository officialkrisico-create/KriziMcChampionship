package nl.kmc.pyropanic;

import java.util.BitSet;

/** One attack: the tiles are shown at {@code show} and hit at {@code hit} (ticks from the start of the wave). A fake one never hits. */
public record Impact(int show, int hit, Pattern pattern, Pattern.Shape shape, boolean fake) {
    public BitSet tiles() { return shape.tiles; }
    /** From when you can know where it lands: a gust of wind may move it after it was shown. */
    public int known() { return show + shape.gust; }
    /** The attack it belongs to: some run over the roof and hit part after part. */
    public Pattern.Shape whole() { return shape.whole == null ? shape : shape.whole; }
    public boolean part() { return shape.whole != null; }
}
