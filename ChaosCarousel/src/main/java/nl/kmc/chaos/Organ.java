package nl.kmc.chaos;

import org.bukkit.Location;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;

import java.util.Random;

/** The fairground organ: a waltz of our own that goes faster, and more out of tune, with every rule that is added. */
final class Organ {

    /** Three notes a bar, sixteen bars; the number is the place on the note block, -1 is a rest. */
    static final int[] TUNE = {
            13, 18, 17, 18, 20, 22, 20, 18, 15, 13, -1, 13, 11, 15, 18, 17, 15, 13, 15, 13, 11, 10, -1, 10,
            13, 18, 17, 18, 20, 22, 23, 22, 20, 22, -1, 18, 20, 23, 20, 17, 20, 17, 18, 13, 10, 6, -1, -1};
    /** The bass of every bar. */
    static final int[] BASS = {6, 6, 11, 6, 11, 13, 1, 6, 6, 6, 11, 6, 13, 13, 6, 6};

    private final Random rnd = new Random();
    private int wait, at;

    /** Ticks per note with this many rules. */
    static int pace(int rules) { return Math.max(3, 7 - rules); }
    /** How far a note may be off, as a part of its pitch. */
    static double wrong(int rules) { return rules <= 1 ? 0.004 : 0.012 * rules; }
    static double pitch(int note) { return Math.pow(2, (note - 12) / 12.0); }

    /** Every tick. */
    void tick(Location from, int rules) {
        if (--wait > 0) return;
        wait = pace(rules);
        int i = at++ % TUNE.length, bar = i / 3, beat = i % 3;
        double off = 1 + (rnd.nextDouble() * 2 - 1) * wrong(rules);
        if (TUNE[i] >= 0) { play(from, Sound.BLOCK_NOTE_BLOCK_FLUTE, 1.1f, pitch(TUNE[i]) * off); if (rules > 2) play(from, Sound.BLOCK_NOTE_BLOCK_BIT, 0.35f, pitch(TUNE[i]) * (2 - off)); }
        if (beat == 0) play(from, Sound.BLOCK_NOTE_BLOCK_BASS, 1.2f, pitch(BASS[bar]) * off);
        else { play(from, Sound.BLOCK_NOTE_BLOCK_GUITAR, 0.5f, pitch(Math.min(24, BASS[bar] + 7)) * off); play(from, Sound.BLOCK_NOTE_BLOCK_HAT, 0.3f, 1.4); }
    }

    private static void play(Location l, Sound s, float volume, double pitch) { l.getWorld().playSound(l, s, SoundCategory.RECORDS, volume * 2, (float) Math.max(0.5, Math.min(2, pitch))); }
}
