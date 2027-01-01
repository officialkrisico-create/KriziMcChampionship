package nl.kmc.kmccore.director;

import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Holds the clock of the potion effects while {@code /pause} is on: what somebody had when the pause began, he has at the resume,
 * with the same time left. An effect that is taken away during the pause (the game was stopped) stays away.
 */
final class PausedEffects {

    /** So often an effect gets its time back; a client shows seconds, so nobody sees it count down. */
    private static final int SLACK = 10;

    private final Map<UUID, Map<PotionEffectType, PotionEffect>> before = new HashMap<>();

    void remember(Player p) {
        Map<PotionEffectType, PotionEffect> now = new HashMap<>();
        for (PotionEffect e : p.getActivePotionEffects()) if (!e.isInfinite()) now.put(e.getType(), e);
        before.put(p.getUniqueId(), now);
    }

    /** Called every other tick of the pause. */
    void hold(Player p) { giveBack(p, SLACK); }

    void release(Player p) { giveBack(p, 0); }

    void clear() { before.clear(); }

    private void giveBack(Player p, int slack) {
        var mine = before.get(p.getUniqueId());
        if (mine == null) return;
        for (PotionEffect was : mine.values()) {
            PotionEffect now = p.getPotionEffect(was.getType());
            if (now != null && now.getAmplifier() == was.getAmplifier() && !now.isInfinite() && due(was.getDuration(), now.getDuration(), slack)) p.addPotionEffect(was);
        }
    }

    /** Must this effect get its time back? A short one sooner, or it would be over before that. */
    static boolean due(int was, int now, int slack) { return now < was && (was - now >= slack || now <= slack); }
}
