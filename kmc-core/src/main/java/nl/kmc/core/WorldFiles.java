package nl.kmc.core;

import org.bukkit.Bukkit;
import org.bukkit.World;

import java.io.File;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Where a world lives on disk, on every server version. Since Minecraft 26.1 a world is no longer a folder next to the main
 * world ({@code <container>/<name>}): every world is a dimension inside the main level, at
 * {@code <level>/dimensions/<namespace>/<key>}. Code that looked at {@code new File(getWorldContainer(), name)} no longer
 * finds the worlds it made itself (a Bingo template that "does not exist", void worlds that are never loaded again).
 * This class asks the server first (a loaded world knows its own folder) and otherwise works out the place from the main
 * world's folder, trying the old place as well.
 */
public final class WorldFiles {

    private WorldFiles() { }

    /** The key a world of this name gets (what {@code new WorldCreator(name)} uses): lower case, spaces as underscores. */
    public static String keyOf(String name) {
        return name == null ? "" : name.toLowerCase(Locale.ENGLISH).replace(" ", "_");
    }

    /**
     * The candidate folders for a world called {@code name}, best first: the dimensions folder next to the main world's
     * (26.1 and later) and the old place in the world container.
     *
     * @param mainWorldFolder the folder of the main (over)world, e.g. {@code .../world/dimensions/minecraft/overworld}
     */
    public static List<File> candidates(File mainWorldFolder, File container, String name) {
        List<File> out = new ArrayList<>();
        if (mainWorldFolder != null) {
            Path p = mainWorldFolder.toPath();
            Path ns = p.getParent();                                          // .../dimensions/minecraft
            Path dims = ns == null ? null : ns.getParent();                    // .../dimensions
            if (dims != null && dims.getFileName() != null && dims.getFileName().toString().equals("dimensions"))
                out.add(ns.resolve(keyOf(name)).toFile());
        }
        if (container != null) out.add(new File(container, name));
        return out;
    }

    private static File mainFolder() {
        var worlds = Bukkit.getWorlds();
        return worlds.isEmpty() ? null : worlds.get(0).getWorldFolder();
    }

    /** The folder of the world: a loaded world's own folder, else the first candidate that exists, else where it would be made. */
    public static File folderOf(String name) {
        World w = Bukkit.getWorld(name);
        if (w != null) return w.getWorldFolder();
        List<File> c = candidates(mainFolder(), Bukkit.getWorldContainer(), name);
        for (File f : c) if (f.isDirectory()) return f;
        return c.get(0);
    }

    /** True when the world is loaded or its files are on disk. */
    public static boolean exists(String name) {
        if (name == null || name.isBlank()) return false;
        if (Bukkit.getWorld(name) != null) return true;
        for (File f : candidates(mainFolder(), Bukkit.getWorldContainer(), name)) if (f.isDirectory()) return true;
        return false;
    }

    /** Where the files of a NEW world of this name have to go (to copy a template into): the place this server uses. */
    public static File newFolderFor(String name) {
        return candidates(mainFolder(), Bukkit.getWorldContainer(), name).get(0);
    }
}
