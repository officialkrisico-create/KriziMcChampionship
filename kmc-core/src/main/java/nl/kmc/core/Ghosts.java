package nl.kmc.core;

import org.bukkit.GameMode;
import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The "ghost" a player becomes when he is out of a game (eliminated, finished, dead): invisible, flying in
 * creative mode and unable to touch anything (see {@code GhostListener} in KMCCore, which blocks the touching and
 * plays the death screen). It replaces spectator mode as the "out" state, so nobody has to click respawn and the
 * player floats on where he was.
 *
 * <p>Games must not look at {@code GameMode.SPECTATOR} to know whether somebody is out any more: they use
 * {@link #isOut(Player)} (spectator mode, as the camera still uses, or a ghost) and {@link #apply(Player)}.
 */
public final class Ghosts {

    private static final Set<UUID> GHOSTS = ConcurrentHashMap.newKeySet();
    /** Ghosts that were made just now and whose death screen has not been shown yet. */
    private static final Set<UUID> FRESH = ConcurrentHashMap.newKeySet();

    private Ghosts() {}

    public static boolean isGhost(UUID id) { return id != null && GHOSTS.contains(id); }

    public static boolean isGhost(Player p) { return p != null && GHOSTS.contains(p.getUniqueId()); }

    /** True when the player is out of the game: a ghost, or in (camera / admin) spectator mode. */
    public static boolean isOut(Player p) {
        return p != null && (p.getGameMode() == GameMode.SPECTATOR || GHOSTS.contains(p.getUniqueId()));
    }

    /** Whether the death screen still has to be shown for this new ghost (and marks it as shown). */
    public static boolean consumeFresh(UUID id) { return FRESH.remove(id); }

    /** The player is done (finished, or out of time): the same ghost, without the screen that says he died. */
    public static void finished(Player p) {
        if (p != null) GHOSTS.add(p.getUniqueId());        // already a ghost, so apply() does not count it as a death
        apply(p);
    }

    /** The player is out: invisible, flying, invulnerable and not solid. Safe to call twice. */
    public static void apply(Player p) {
        if (p == null) return;
        UUID id = p.getUniqueId();
        if (GHOSTS.add(id)) FRESH.add(id);
        p.setGameMode(GameMode.CREATIVE);                 // the listener sees the ghost and shows the death screen
        try {
            p.setAllowFlight(true);
            p.setFlying(true);
            p.addPotionEffect(new PotionEffect(PotionEffectType.INVISIBILITY, PotionEffect.INFINITE_DURATION, 0,
                    false, false, false));
            p.setInvulnerable(true);
            p.setCollidable(false);
            p.setFireTicks(0);
            p.setFallDistance(0f);
            p.setCanPickupItems(false);
        } catch (Throwable ignored) { /* cosmetic: never let a ghost break a game */ }
    }

    /**
     * Puts back what a ghost must always have, without touching its game mode: invisible, able to fly (and flying when
     * it is in the air), not solid and invulnerable. Cut-scenes, effect clears and teleports can undo these; the
     * ghost listener calls this every second so a ghost never shows up or drops out of the air.
     */
    public static void reassert(Player p) {
        if (p == null || !isGhost(p) || p.getGameMode() == GameMode.SPECTATOR) return;
        try {
            if (p.getGameMode() != GameMode.CREATIVE) return;
            if (!p.hasPotionEffect(PotionEffectType.INVISIBILITY))
                p.addPotionEffect(new PotionEffect(PotionEffectType.INVISIBILITY, PotionEffect.INFINITE_DURATION, 0, false, false, false));
            if (!p.getAllowFlight()) p.setAllowFlight(true);
            if (!p.isFlying() && !p.isOnGround()) p.setFlying(true);
            if (p.isCollidable()) p.setCollidable(false);
            if (!p.isInvulnerable()) p.setInvulnerable(true);
        } catch (Throwable ignored) { /* cosmetic */ }
    }

    /** The player is a normal player again (called when the game mode changes away from the ghost's). */
    public static void clear(Player p) {
        if (p == null) return;
        UUID id = p.getUniqueId();
        FRESH.remove(id);
        if (!GHOSTS.remove(id)) return;
        try {
            p.removePotionEffect(PotionEffectType.INVISIBILITY);
            p.setInvulnerable(false);
            p.setCollidable(true);
            p.setCanPickupItems(true);
        } catch (Throwable ignored) { }
    }
}
