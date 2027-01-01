package nl.kmc.kmccore.presentation.opening;

import nl.kmc.kmccore.presentation.TeamJingles;
import org.bukkit.Sound;

import java.util.ArrayList;
import java.util.List;

/**
 * The music under the opening show, played with note blocks: 120 beats a minute, so a bar takes 40 ticks. The show is written on the same
 * bars ({@link GrandShow}). Pure: which notes sound at which step.
 */
final class ShowMusic {

    /** A bar is eight steps of five ticks. */
    static final int STEP = 5, BAR = 8 * STEP;

    record Note(Sound sound, float volume, float pitch) { }

    /** The part of the show a bar belongs to. */
    enum Part { OPEN, DRONES, BUILD, SILENCE, FINALE, OVER }

    /** The first bar of every part, counted from zero (= the end of the countdown). */
    static final int DRONES = 7, BUILD = 19, SILENCE = 27, FINALE = 28, OVER = 37, END = 39;

    /** Four chords that keep going round: the low note and three above it, in half tones of a note block. */
    private static final int[][] CHORDS = {{0, 12, 15, 19}, {8, 12, 15, 20}, {3, 10, 15, 19}, {10, 14, 17, 22}};

    private ShowMusic() { }

    static Part part(int bar) {
        return bar >= OVER ? Part.OVER : bar >= FINALE ? Part.FINALE : bar >= SILENCE ? Part.SILENCE : bar >= BUILD ? Part.BUILD : bar >= DRONES ? Part.DRONES : Part.OPEN;
    }

    static List<Note> at(int step) {
        int bar = step / 8, s = step % 8;
        int[] c = CHORDS[bar % 4];
        List<Note> out = new ArrayList<>();
        switch (part(bar)) {
            case OPEN -> { band(out, s, c); lead(out, s, c, Sound.BLOCK_NOTE_BLOCK_PLING, 0.6f); }
            case DRONES -> {                                                           // small and wide: harp and chimes, a low note per bar
                out.add(note(Sound.BLOCK_NOTE_BLOCK_HARP, 0.8f, c[new int[]{1, 2, 3, 2, 1, 3, 2, 3}[s]]));
                if (s == 0) { out.add(note(Sound.BLOCK_NOTE_BLOCK_BASS, 1f, c[0])); out.add(note(Sound.BLOCK_NOTE_BLOCK_CHIME, 0.7f, c[3])); }
                if (bar >= DRONES + 6 && s % 4 == 0) out.add(note(Sound.BLOCK_NOTE_BLOCK_BASEDRUM, 0.6f, 6));
            }
            case BUILD -> {
                int far = bar - BUILD;                                                 // 0..7: the snare gets faster and faster
                if (s % 2 == 0) out.add(note(Sound.BLOCK_NOTE_BLOCK_BASEDRUM, 1f, 6));
                if (far >= 6 || (far >= 3 ? s % 2 == 0 : s % 4 == 0)) out.add(note(Sound.BLOCK_NOTE_BLOCK_SNARE, 0.4f + far * 0.07f, 4 + far * 2));
                out.add(note(Sound.BLOCK_NOTE_BLOCK_BASS, 0.9f, c[0]));
                if (far >= 2) lead(out, s, c, Sound.BLOCK_NOTE_BLOCK_BIT, 0.4f + far * 0.04f);
            }
            case SILENCE -> { if (s == 0 || s == 1 || s == 4 || s == 5) out.add(new Note(Sound.ENTITY_WARDEN_HEARTBEAT, 1f, 0.8f)); }
            case FINALE -> {
                band(out, s, c);
                lead(out, s, c, Sound.BLOCK_NOTE_BLOCK_BELL, 0.7f);
                if (s % 2 == 0) out.add(note(Sound.BLOCK_NOTE_BLOCK_PLING, 0.7f, c[3 - s / 2 % 3]));
            }
            case OVER -> { if (bar == OVER && s == 0) for (int n : CHORDS[0]) out.add(note(Sound.BLOCK_NOTE_BLOCK_CHIME, 0.9f, n)); }
        }
        return out;
    }

    private static void band(List<Note> out, int s, int[] c) {
        if (s % 2 == 0) out.add(note(Sound.BLOCK_NOTE_BLOCK_BASEDRUM, 1f, 6)); else out.add(note(Sound.BLOCK_NOTE_BLOCK_HAT, 0.5f, 12));
        if (s % 4 == 2) out.add(note(Sound.BLOCK_NOTE_BLOCK_SNARE, 0.8f, 10));
        if (s != 3 && s != 7) out.add(note(Sound.BLOCK_NOTE_BLOCK_BASS, 1f, c[0]));
    }

    /** The tune: high, low, high through the chord. */
    private static void lead(List<Note> out, int s, int[] c, Sound sound, float volume) {
        out.add(note(sound, volume, c[new int[]{3, 2, 3, 1, 2, 3, 2, 1}[s]]));
    }

    private static Note note(Sound sound, float volume, int half) { return new Note(sound, volume, TeamJingles.pitch(half)); }
}
