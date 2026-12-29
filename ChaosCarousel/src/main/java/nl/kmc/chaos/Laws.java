package nl.kmc.chaos;

import java.util.*;

/** The choices of the floor rules that must be fair, apart from the server so they can be tested. */
final class Laws {

    /** Ticks between hearing the safe colour and the fall of the others. */
    static final int COLOUR_TIME = 80;

    private Laws() { }

    /** 0..3; every colour comes back every four tiles and shifts per ring. */
    static int colour(int tile) { return Math.floorMod(Disc.sector(tile) + Disc.ring(tile), 4); }

    /** A third of the tiles at most, never two next to each other in a ring. */
    static Set<Integer> trapdoors(Random rnd, int rings) {
        List<Integer> all = new ArrayList<>();
        for (int t = 1; t < 1 + rings * Disc.SECTORS; t++) all.add(t);
        Collections.shuffle(all, rnd);
        Set<Integer> out = new LinkedHashSet<>();
        for (int t : all) {
            if (out.size() >= rings * Disc.SECTORS / 3) break;
            int r = Disc.ring(t), s = Disc.sector(t);
            if (!out.contains(Disc.tile(r, s + 1)) && !out.contains(Disc.tile(r, s - 1))) out.add(t);
        }
        return out;
    }
}
