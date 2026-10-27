package nl.kmc.kmccore.arena;

import org.bukkit.configuration.file.YamlConfiguration;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import java.util.zip.ZipOutputStream;

/**
 * An arena as one zip file, to download and to carry to another server:
 * <pre>
 *   manifest.yml      what it is (game, arena, world, bounds, what is inside)
 *   config.yml        the arena settings (the same file the arena system keeps per arena)
 *   blocks.kmcarena   the saved blocks (optional)
 *   scenery.kmcarena  entities, chest contents, signs, banners, skulls ... (optional)
 *   files/&lt;name&gt;      extra files of the thing (for the lobby: podium.yml, presenter.yml, ...)
 * </pre>
 * Reading is strict: only those names are accepted, nothing can leave the target folder, and the size is capped, so a
 * strange zip can not write somewhere else or fill the disk. No server needed.
 */
public final class ArenaPackage {

    private ArenaPackage() { }

    public static final int FORMAT = 1;

    public record Manifest(int format, String game, String arena, long exported, String world, int[] bounds,
                           boolean blocks, List<String> files) { }

    // ── Writing ───────────────────────────────────────────────────────────────

    /** @param config the settings file (or null), @param blocks the blocks file (or null), @param extras name -> file */
    public static void write(File zip, Manifest m, File config, File blocks, Map<String, File> extras) throws IOException {
        write(zip, m, config, blocks, null, extras);
    }

    /** @param scenery the scenery file (or null) */
    public static void write(File zip, Manifest m, File config, File blocks, File scenery, Map<String, File> extras) throws IOException {
        Files.createDirectories(zip.getParentFile().toPath());
        File tmp = new File(zip.getParentFile(), zip.getName() + ".tmp");
        List<String> names = new ArrayList<>();
        if (extras != null) for (String n : extras.keySet()) if (safeName(n) && extras.get(n) != null && extras.get(n).isFile()) names.add(n);
        try (ZipOutputStream out = new ZipOutputStream(Files.newOutputStream(tmp.toPath()))) {
            YamlConfiguration y = new YamlConfiguration();
            y.set("format", FORMAT);
            y.set("game", m.game());
            y.set("arena", m.arena());
            y.set("exported", m.exported());
            y.set("world", m.world() == null ? "" : m.world());
            if (m.bounds() != null) { List<Integer> b = new ArrayList<>(); for (int v : m.bounds()) b.add(v); y.set("bounds", b); }
            y.set("blocks", blocks != null && blocks.isFile());
            y.set("files", names);
            put(out, "manifest.yml", y.saveToString().getBytes(StandardCharsets.UTF_8));
            if (config != null && config.isFile()) put(out, "config.yml", Files.readAllBytes(config.toPath()));
            if (blocks != null && blocks.isFile()) put(out, "blocks.kmcarena", Files.readAllBytes(blocks.toPath()));
            if (scenery != null && scenery.isFile()) put(out, "scenery.kmcarena", Files.readAllBytes(scenery.toPath()));
            for (String n : names) put(out, "files/" + n, Files.readAllBytes(extras.get(n).toPath()));
        }
        Files.move(tmp.toPath(), zip.toPath(), StandardCopyOption.REPLACE_EXISTING);
    }

    private static void put(ZipOutputStream out, String name, byte[] data) throws IOException {
        out.putNextEntry(new ZipEntry(name));
        out.write(data);
        out.closeEntry();
    }

    /** A plain file name: letters, digits, dots, dashes and underscores, no path, no hidden file. */
    static boolean safeName(String n) {
        return n != null && !n.isEmpty() && n.length() <= 64 && !n.startsWith(".") && n.matches("[A-Za-z0-9._-]+");
    }

    // ── Reading ───────────────────────────────────────────────────────────────

    public static Manifest readManifest(File zip) throws IOException {
        try (ZipFile z = new ZipFile(zip)) {
            ZipEntry e = z.getEntry("manifest.yml");
            if (e == null) throw new IOException("no manifest.yml: this is not an arena package");
            if (e.getSize() > 64 * 1024) throw new IOException("manifest too large");
            YamlConfiguration y = new YamlConfiguration();
            try (InputStream in = z.getInputStream(e)) {
                y.loadFromString(new String(in.readAllBytes(), StandardCharsets.UTF_8));
            } catch (org.bukkit.configuration.InvalidConfigurationException ex) {
                throw new IOException("manifest unreadable: " + ex.getMessage());
            }
            if (y.getInt("format") != FORMAT) throw new IOException("unknown package format " + y.getInt("format"));
            String game = ArenaNames.clean(y.getString("game"));
            if (game == null) throw new IOException("the package names no game");
            String arena = ArenaNames.clean(y.getString("arena"));
            List<Integer> b = y.getIntegerList("bounds");
            return new Manifest(FORMAT, game, arena == null ? ArenaNames.MAIN : arena, y.getLong("exported"), y.getString("world", ""),
                    b.size() == 6 ? new int[]{b.get(0), b.get(1), b.get(2), b.get(3), b.get(4), b.get(5)} : null,
                    y.getBoolean("blocks"), y.getStringList("files"));
        }
    }

    /**
     * Extracts config.yml, blocks.kmcarena, scenery.kmcarena and files/* into {@code target} (files/ becomes {@code target/files}).
     * Everything else in the zip is ignored, names are checked, and at most {@code maxBytes} are written.
     *
     * @return the names that were extracted
     */
    public static List<String> extract(File zip, File target, long maxBytes) throws IOException {
        List<String> done = new ArrayList<>();
        Map<String, File> wanted = new LinkedHashMap<>();
        try (ZipFile z = new ZipFile(zip)) {
            long total = 0;
            var entries = z.entries();
            while (entries.hasMoreElements()) {
                ZipEntry e = entries.nextElement();
                String n = e.getName();
                File dest;
                if (n.equals("config.yml") || n.equals("blocks.kmcarena") || n.equals("scenery.kmcarena")) dest = new File(target, n);
                else if (n.startsWith("files/") && safeName(n.substring(6))) dest = new File(new File(target, "files"), n.substring(6));
                else continue;
                if (e.isDirectory()) continue;
                if (!dest.getCanonicalPath().startsWith(target.getCanonicalPath() + File.separator)) throw new IOException("unsafe path in package: " + n);
                wanted.put(n, dest);
            }
            Files.createDirectories(target.toPath());
            for (var en : wanted.entrySet()) {
                ZipEntry e = z.getEntry(en.getKey());
                File dest = en.getValue();
                Files.createDirectories(dest.getParentFile().toPath());
                File tmp = new File(dest.getParentFile(), dest.getName() + ".tmp");
                try (InputStream in = z.getInputStream(e); OutputStream out = Files.newOutputStream(tmp.toPath())) {
                    byte[] buf = new byte[16 * 1024];
                    int r;
                    while ((r = in.read(buf)) > 0) {
                        total += r;
                        if (total > maxBytes) { out.close(); Files.deleteIfExists(tmp.toPath()); throw new IOException("package too large (more than " + maxBytes + " bytes)"); }
                        out.write(buf, 0, r);
                    }
                }
                Files.move(tmp.toPath(), dest.toPath(), StandardCopyOption.REPLACE_EXISTING);
                done.add(en.getKey());
            }
        }
        return done;
    }
}
