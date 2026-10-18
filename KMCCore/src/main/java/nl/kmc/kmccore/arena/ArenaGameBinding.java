package nl.kmc.kmccore.arena;

import org.bukkit.plugin.java.JavaPlugin;

import java.util.List;

/**
 * What the central arena system needs to know about a game, offered by the game itself. Every game that extends
 * {@code AbstractGamePlugin} gets one automatically; a plain plugin registers one with {@link ArenaService#bind}.
 * There is nothing game-specific in the arena system itself: a game says where its arena data lives in its config
 * and how to validate it.
 */
public interface ArenaGameBinding {

    String gameId();

    String displayName();

    JavaPlugin plugin();

    /**
     * The config sections (dotted paths allowed) that hold the arena of this game: world, spawns, regions,
     * checkpoints, goals. The game's own commands write them; the arena system mirrors them.
     */
    default List<String> arenaSections() { return ArenaSpec.DEFAULT_SECTIONS; }

    /** The game's own validation of the arena that is configured right now (empty = ready to play). */
    List<String> issues();

    /** Extra files that belong to this game's arena and travel with a download (name -> file; only files that exist). */
    default java.util.Map<String, java.io.File> extraFiles() { return java.util.Map.of(); }

    /** The box whose blocks are saved for this arena, when the game knows better than the default; null = work it out from the data. */
    default int[] preferredBounds(java.util.Map<String, Object> tree) { return null; }

    /** Whether {@code /kmctest} can generate a throw-away arena for this game. */
    boolean supportsTestArena();
}
