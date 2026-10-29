package nl.kmc.game.api;

import nl.kmc.kmccore.KMCCore;
import org.bukkit.Location;
import org.bukkit.entity.Player;

import java.util.Collection;

/**
 * The host scene of a game's start: after the intro and the arena flyover the host appears in the arena, the camera
 * goes to him and he presents the game; then he leaves and the game goes on. One entry point for every game's start flow
 * ({@link StandardStartFlow} and the three games with their own flow), so they all behave the same and a game that is run
 * without the host (not placed, not in a KMCAuto session, switched off) simply carries on as before.
 */
public final class HostArenaScene {

    private HostArenaScene() { }

    /**
     * Starts the scene.
     *
     * @param done runs when the scene is over (finished, skipped or stopped), NOT when there was no scene
     * @return true when a scene runs (then {@code done} follows later); false when there is none and the caller must
     *         go on by itself
     */
    public static boolean play(String gameId, Location center, Collection<? extends Player> players, Runnable done) {
        if (nl.kmc.core.Series.later(gameId)) return false;            // round 2 and 3 of a series: nothing is explained again
        try {
            KMCCore core = KMCCore.getInstance();
            var host = core == null ? null : core.getHost();
            return host != null && host.presentInArena(gameId, center, players, done);
        } catch (Throwable t) {
            return false;
        }
    }

    /** The game stopped during the scene: the host goes back to his place and {@code done} is never called. */
    public static void cancel(String gameId) {
        try {
            KMCCore core = KMCCore.getInstance();
            var host = core == null ? null : core.getHost();
            if (host != null) host.cancelArenaScene(gameId);
        } catch (Throwable ignored) { /* no KMCCore (tests) */ }
    }

    /** Whether the host's rules replace the game's own tutorial tips after a scene that played. */
    public static boolean replacesTutorial() {
        try {
            KMCCore core = KMCCore.getInstance();
            return core == null || core.getConfig().getBoolean("host.arena-scene.replace-tutorial", true);
        } catch (Throwable t) {
            return true;
        }
    }
}
