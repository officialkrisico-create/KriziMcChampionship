package nl.kmc.kmccore.music;

import nl.kmc.kmccore.KMCCore;
import org.bukkit.Bukkit;
import org.bukkit.Sound;
import org.bukkit.entity.Player;

import java.util.Collection;
import java.util.List;

/**
 * The tune of KMC: five notes that come back at every big moment, so that after one evening everybody can hum them. There are three to choose
 * from ({@code kmc-tune} in config.yml, listen with {@code /kmctune}).
 */
public final class KmcTune {

    /** @param notes semitones 0-24; {@code at} the tick every note starts; {@code chord} what sounds under the last one */
    public record Tune(String name, int[] notes, int[] at, int[] chord) { }

    public static final List<Tune> ALL = List.of(
            new Tune("Fanfare", new int[]{7, 7, 12, 11, 14}, new int[]{0, 3, 6, 14, 18}, new int[]{2, 7, 11}),
            new Tune("Avontuur", new int[]{0, 7, 12, 10, 15}, new int[]{0, 5, 10, 15, 20}, new int[]{3, 8, 12}),
            new Tune("Spelletje", new int[]{12, 16, 19, 14, 17}, new int[]{0, 3, 6, 11, 14}, new int[]{5, 9, 12}));

    /** How it sounds: in full with a chord and a bell, or small for a moment in between. */
    public enum Way { FULL, SMALL }

    private KmcTune() { }

    public static int chosen(KMCCore plugin) { return Math.max(1, Math.min(ALL.size(), plugin.getConfig().getInt("kmc-tune.choice", 1))); }

    public static int ticks(Tune t) { return t.at()[t.at().length - 1] + 20; }

    private static float pitch(int half) { return (float) Math.pow(2, (Math.max(0, Math.min(24, half)) - 12) / 12.0); }

    /** For everybody, after {@code delay} ticks. */
    public static void play(KMCCore plugin, Way way, int delay) {
        if (plugin.isEnabled() && plugin.getConfig().getBoolean("kmc-tune.enabled", true))
            Bukkit.getScheduler().runTaskLater(plugin, () -> play(plugin, ALL.get(chosen(plugin) - 1), way, Bukkit.getOnlinePlayers()), Math.max(1, delay));
    }

    public static void play(KMCCore plugin, Tune tune, Way way, Collection<? extends Player> who) {
        List<Player> to = List.copyOf(who);
        for (int i = 0; i < tune.notes().length; i++) {
            final int n = tune.notes()[i];
            final boolean last = i == tune.notes().length - 1;
            Bukkit.getScheduler().runTaskLater(plugin, () -> {
                for (Player p : to) {
                    if (!p.isOnline()) continue;
                    if (way == Way.SMALL) { p.playSound(p, Sound.BLOCK_NOTE_BLOCK_CHIME, 0.6f, pitch(n)); continue; }
                    p.playSound(p, Sound.BLOCK_NOTE_BLOCK_PLING, 0.9f, pitch(n));
                    p.playSound(p, Sound.BLOCK_NOTE_BLOCK_BELL, 0.5f, pitch(n));
                    p.playSound(p, Sound.BLOCK_NOTE_BLOCK_BASS, 0.8f, pitch(n));
                    if (!last) continue;
                    for (int c : tune.chord()) p.playSound(p, Sound.BLOCK_NOTE_BLOCK_HARP, 0.8f, pitch(c));
                    p.playSound(p, Sound.BLOCK_NOTE_BLOCK_BASEDRUM, 1f, 1f);
                }
            }, tune.at()[i] + 1L);
        }
    }
}
