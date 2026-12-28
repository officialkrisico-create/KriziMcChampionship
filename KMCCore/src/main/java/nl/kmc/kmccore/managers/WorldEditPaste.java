package nl.kmc.kmccore.managers;

import com.sk89q.worldedit.EditSession;
import com.sk89q.worldedit.WorldEdit;
import com.sk89q.worldedit.bukkit.BukkitAdapter;
import com.sk89q.worldedit.extent.clipboard.Clipboard;
import com.sk89q.worldedit.extent.clipboard.io.ClipboardFormat;
import com.sk89q.worldedit.extent.clipboard.io.ClipboardFormats;
import com.sk89q.worldedit.extent.clipboard.io.ClipboardReader;
import com.sk89q.worldedit.function.operation.Operation;
import com.sk89q.worldedit.function.operation.Operations;
import com.sk89q.worldedit.math.BlockVector3;
import com.sk89q.worldedit.session.ClipboardHolder;
import com.sk89q.worldedit.world.World;
import org.bukkit.Location;
import org.bukkit.plugin.Plugin;

import java.io.File;
import java.io.FileInputStream;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Level;

/** All WorldEdit code of KMCCore. Only touched when WorldEdit is there: without it this class cannot even be loaded. */
final class WorldEditPaste {

    private final Plugin plugin;
    private final File schematicFolder;
    /** Clipboards by schematic filename; read in the background, pasted on the main thread. */
    private final Map<String, Clipboard> cache = new ConcurrentHashMap<>();

    WorldEditPaste(Plugin plugin, File schematicFolder) {
        this.plugin = plugin;
        this.schematicFolder = schematicFolder;
    }

    boolean paste(String schematicName, Location origin) {
        Clipboard clipboard = load(schematicName);
        if (clipboard == null) return false;

        World weWorld = BukkitAdapter.adapt(origin.getWorld());
        BlockVector3 pasteLoc = BlockVector3.at(origin.getBlockX(), origin.getBlockY(), origin.getBlockZ());

        try (EditSession editSession = WorldEdit.getInstance().newEditSessionBuilder()
                .world(weWorld)
                .maxBlocks(-1)
                .build()) {

            Operation operation = new ClipboardHolder(clipboard)
                    .createPaste(editSession)
                    .to(pasteLoc)
                    .ignoreAirBlocks(false)
                    .build();

            Operations.complete(operation);
            plugin.getLogger().info("Pasted schematic '" + schematicName + "' at "
                    + origin.getBlockX() + "," + origin.getBlockY() + "," + origin.getBlockZ());
            return true;

        } catch (Exception e) {
            plugin.getLogger().log(Level.SEVERE, "Failed to paste schematic " + schematicName, e);
            return false;
        }
    }

    /** Horizontal size of a schematic (reads it when needed), or -1 when it cannot be read. */
    int size(String schematicName) {
        Clipboard cb = load(schematicName);
        if (cb == null) return -1;
        BlockVector3 dim = cb.getDimensions();
        return Math.max(dim.x(), dim.z());
    }

    void clearCache() { cache.clear(); }

    Clipboard load(String schematicName) {
        if (cache.containsKey(schematicName)) return cache.get(schematicName);

        File file = new File(schematicFolder, schematicName);
        if (!file.exists()) {
            plugin.getLogger().warning("Schematic file not found: " + file.getAbsolutePath());
            return null;
        }

        ClipboardFormat format = ClipboardFormats.findByFile(file);
        if (format == null) {
            plugin.getLogger().warning("Unknown schematic format: " + schematicName);
            return null;
        }

        try (FileInputStream fis = new FileInputStream(file);
             ClipboardReader reader = format.getReader(fis)) {
            Clipboard clipboard = reader.read();
            cache.put(schematicName, clipboard);
            plugin.getLogger().info("Loaded schematic: " + schematicName);
            return clipboard;
        } catch (Exception e) {
            plugin.getLogger().log(Level.SEVERE, "Failed to load schematic " + schematicName, e);
            return null;
        }
    }
}
