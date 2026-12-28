package nl.kmc.kmccore.scoring;

import java.util.HashMap;
import java.util.Map;
import java.util.function.LongSupplier;

/**
 * Stops the same award from being paid twice: a game that ends through two paths at once, or a kill that both the game and the general
 * kill listener see. The same key counts once per time window; a rerun or the next game is later than that and pays normally.
 */
public final class AwardGuard {

    private final LongSupplier clock;
    private final Map<String, Long> until = new HashMap<>();

    public AwardGuard(LongSupplier clockMs) { this.clock = clockMs; }

    /** True the first time this key is seen within {@code windowMs}. */
    public synchronized boolean first(String key, long windowMs) {
        long now = clock.getAsLong();
        if (until.size() > 500) until.values().removeIf(t -> t <= now);
        Long blocked = until.get(key);
        if (blocked != null && blocked > now) return false;
        until.put(key, now + windowMs);
        return true;
    }

    /** True when this key was seen and its window is still open. */
    public synchronized boolean seen(String key) {
        Long blocked = until.get(key);
        return blocked != null && blocked > clock.getAsLong();
    }

    public synchronized void clear() { until.clear(); }
}
