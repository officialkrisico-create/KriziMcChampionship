package nl.kmc.kmccore.managers;

import nl.kmc.kmccore.KMCCore;
import org.bukkit.Location;

import java.io.File;

/**
 * Loads, pastes, and clears arena schematics.
 *
 * <p>Each game has exactly ONE arena schematic configured in {@code config.yml}
 * under {@code games.list.<gameId>.schematic} (a filename relative to
 * {@code plugins/KMCCore/schematics/}).
 *
 * <p><b>Reset strategy:</b> Before each paste we save the clipboard so
 * we know the exact bounding box of the arena. To "reset" we simply
 * re-paste the same schematic at the same origin — this overwrites any
 * player-placed blocks and any broken terrain.
 *
 * <p>The origin location for each game is configured at
 * {@code games.list.<gameId>.arena-origin}. Set it in-game with
 * {@code /kmcgame setorigin <gameId>}.
 *
 * <p>Requires WorldEdit or FastAsyncWorldEdit. If neither is installed
 * the manager logs a warning and schematic features become no-ops.
 */
public class SchematicManager {

    private final KMCCore plugin;
    private final File    schematicFolder;

    private final boolean worldEditAvailable;
    /** Null without WorldEdit. */
    private WorldEditPaste worldEdit;

    // ----------------------------------------------------------------

    public SchematicManager(KMCCore plugin) {
        this.plugin          = plugin;
        this.schematicFolder = new File(plugin.getDataFolder(), "schematics");
        if (!schematicFolder.exists()) schematicFolder.mkdirs();

        // Detect WorldEdit / FAWE
        worldEditAvailable = plugin.getServer().getPluginManager().getPlugin("WorldEdit") != null
                          || plugin.getServer().getPluginManager().getPlugin("FastAsyncWorldEdit") != null;

        if (worldEditAvailable) {
            worldEdit = new WorldEditPaste(plugin, schematicFolder);
            plugin.getLogger().info("SchematicManager ready — WorldEdit detected.");
        } else {
            plugin.getLogger().warning("WorldEdit not found! Arena schematic features disabled.");
            plugin.getLogger().warning("Install WorldEdit or FastAsyncWorldEdit to enable automatic arena loading.");
        }
    }

    // ----------------------------------------------------------------
    // Public API
    // ----------------------------------------------------------------

    /**
     * Pastes a schematic at the specified location.
     *
     * <p>Runs on the main thread — schematic paste IS blocking.
     * For very large arenas consider calling this async via FAWE's
     * async paste API, but for most use cases this is fine.
     *
     * @param schematicName filename like {@code "skywars.schem"}
     * @param origin        world location where the schematic's minimum
     *                      corner will be placed
     * @return {@code true} on success
     */
    public boolean pasteSchematic(String schematicName, Location origin) {
        if (!worldEditAvailable) {
            plugin.getLogger().warning("Cannot paste schematic — WorldEdit not installed.");
            return false;
        }
        if (origin == null) {
            plugin.getLogger().warning("Cannot paste schematic — origin is null.");
            return false;
        }

        return worldEdit.paste(schematicName, origin);
    }

    /**
     * Paste without the stutter: the schematic is read off the main thread and the chunks around the origin
     * are loaded asynchronously first; only the actual block placement runs on the main thread (one tick).
     * {@code done} is called on the main thread with the result.
     */
    public void pasteSchematicAsync(String schematicName, Location origin, java.util.function.Consumer<Boolean> done) {
        if (!worldEditAvailable || origin == null || origin.getWorld() == null) { done.accept(false); return; }
        org.bukkit.Bukkit.getScheduler().runTaskAsynchronously(plugin, () -> {
            int size = worldEdit.size(schematicName);          // cached afterwards
            org.bukkit.Bukkit.getScheduler().runTask(plugin, () -> {
                if (size < 0) { done.accept(false); return; }
                int radius = size + 16;
                nl.kmc.kmccore.util.ChunkPreloader.preload(plugin, origin, radius, 4, 20 * 15,
                        () -> done.accept(pasteSchematic(schematicName, origin)));
            });
        });
    }

    /**
     * Resets an arena by re-pasting its schematic.
     * This is literally just {@link #pasteSchematic} — the fresh paste
     * overwrites any changes made during the game.
     *
     * @param schematicName filename
     * @param origin        original origin location
     */
    public boolean resetArena(String schematicName, Location origin) {
        plugin.getLogger().info("Resetting arena '" + schematicName + "'...");
        return pasteSchematic(schematicName, origin);
    }

    /** The schematic as a WorldEdit clipboard (cached), or null when it cannot be read or WorldEdit is missing. */
    public com.sk89q.worldedit.extent.clipboard.Clipboard loadClipboard(String schematicName) {
        return worldEdit != null ? worldEdit.load(schematicName) : null;
    }

    /** Clears the clipboard cache — call after schematic files change. */
    public void clearCache() {
        if (worldEdit != null) worldEdit.clearCache();
    }

    // ----------------------------------------------------------------
    // Helpers for game configs
    // ----------------------------------------------------------------

    /**
     * Reads {@code games.list.<gameId>.schematic} from config.
     * @return filename, or {@code null} if not configured
     */
    public String getSchematicForGame(String gameId) {
        return plugin.getConfig().getString("games.list." + gameId + ".schematic");
    }

    /**
     * Reads {@code games.list.<gameId>.arena-origin} from config.
     * @return Location, or {@code null} if not set
     */
    public Location getOriginForGame(String gameId) {
        return plugin.getConfig().getLocation("games.list." + gameId + ".arena-origin");
    }

    /** Saves the origin location for a game. */
    public void setOriginForGame(String gameId, Location origin) {
        plugin.getConfig().set("games.list." + gameId + ".arena-origin", origin);
        plugin.saveConfig();
    }

    /** @return {@code true} if WorldEdit/FAWE is installed. */
    public boolean isWorldEditAvailable() {
        return worldEditAvailable;
    }

    /** @return the schematics folder so admins know where to drop files. */
    public File getSchematicFolder() {
        return schematicFolder;
    }
}
