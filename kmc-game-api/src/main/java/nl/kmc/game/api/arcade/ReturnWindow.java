package nl.kmc.game.api.arcade;

import java.util.*;

/**
 * Who may take his place again in a game where out is out. A player who loses his connection may come back once per
 * game and within a short time, unless he was about to go out anyway: leaving must never be a way to survive.
 */
public final class ReturnWindow {

    private final Map<UUID, Long> until = new HashMap<>();
    private final Set<UUID> used = new HashSet<>();

    public void clear() { until.clear(); used.clear(); }

    /**
     * Somebody who was still in the game left it.
     * @param doomed he was falling, or stood where the next blow lands
     * @return whether he may still come back
     */
    public boolean left(UUID id, long tick, long windowTicks, boolean doomed) {
        if (windowTicks <= 0 || doomed || used.contains(id)) return false;
        until.put(id, tick + windowTicks);
        return true;
    }

    /** He is back: may he play on? That uses up his one time. */
    public boolean back(UUID id, long tick) {
        Long last = until.remove(id);
        return last != null && tick <= last && used.add(id);
    }
}
