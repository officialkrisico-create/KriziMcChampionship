package nl.kmc.kmccore.arena;

import nl.kmc.kmccore.KMCCore;
import org.bukkit.Bukkit;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The lobby as an arena of its own in the arena system ({@code lobby}): the lobby spawn, the area around it, and the
 * files that belong to the lobby (the stage, the host's place, the rank and easter-egg NPCs). It is set up with the
 * existing commands ({@code /kmclobby set}); this class only lets {@code /kmcarena} see it, validate it and download it.
 */
public final class LobbyBinding implements ArenaGameBinding {

    public static final String ID = "lobby";

    private final KMCCore plugin;

    public LobbyBinding(KMCCore plugin) { this.plugin = plugin; }

    @Override public String gameId() { return ID; }

    @Override public String displayName() { return "Lobby"; }

    @Override public JavaPlugin plugin() { return plugin; }

    @Override public List<String> arenaSections() { return List.of("arena.lobby"); }

    @Override
    public List<String> issues() {
        var lobby = plugin.getArenaManager().getLobby();
        if (lobby == null) return List.of("geen lobby ingesteld (/kmclobby set)");
        if (lobby.getWorld() == null || Bukkit.getWorld(lobby.getWorld().getName()) == null) return List.of("de wereld van de lobby is niet geladen");
        return List.of();
    }

    @Override public boolean supportsTestArena() { return false; }

    @Override
    public Map<String, File> extraFiles() {
        Map<String, File> out = new LinkedHashMap<>();
        for (String n : List.of("podium.yml", "presenter.yml", "rank-npcs.yml", "npcs.yml")) {
            File f = new File(plugin.getDataFolder(), n);
            if (f.isFile()) out.put(n, f);
        }
        return out;
    }

    /** A box around the lobby spawn: lobby-radius to every side, a little below and well above it. */
    @Override
    public int[] preferredBounds(Map<String, Object> tree) {
        var p = ArenaSpec.firstPoint(tree);
        if (p == null) return null;
        int r = Math.max(8, plugin.getConfig().getInt("arena-snapshots.lobby-radius", 40));
        return new int[]{(int) Math.floor(p.x()) - r, (int) Math.floor(p.y()) - 16, (int) Math.floor(p.z()) - r,
                (int) Math.floor(p.x()) + r, (int) Math.floor(p.y()) + 48, (int) Math.floor(p.z()) + r};
    }
}
