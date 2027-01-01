package nl.kmc.core;

import org.bukkit.plugin.Plugin;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Files that come with a plugin and may be edited on the server. A file that nobody touched follows the version in the jar; one that was
 * edited stays as it is, and the new version is put next to it as {@code <name>.nieuw}. What was written last is remembered in
 * {@code shipped-files.txt}; {@code old-versions.txt} in the jar knows the versions from before that.
 */
public final class ShippedFiles {

    public enum Result { NEW, SAME, UPDATED, EDITED }

    private ShippedFiles() { }

    public static Result update(Plugin plugin, String path) {
        File dir = plugin.getDataFolder(), file = new File(dir, path), memory = new File(dir, "shipped-files.txt");
        try {
            String jar = read(plugin, path);
            if (jar == null) return Result.SAME;
            Map<String, String> last = memory.isFile() ? parse(Files.readString(memory.toPath())) : new LinkedHashMap<>();
            String disk = file.isFile() ? Files.readString(file.toPath()) : null;
            Result r = decide(disk, jar, last.get(path), String.valueOf(read(plugin, "old-versions.txt")).contains(print(disk) + " " + path));
            if (r == Result.NEW || r == Result.UPDATED) write(file, jar);
            else if (r == Result.EDITED && !print(jar).equals(last.get(path + ".nieuw"))) {
                write(new File(dir, path + ".nieuw"), jar);
                plugin.getLogger().info(path + " is op deze server aangepast en blijft zoals hij is; de nieuwe versie staat ernaast als " + path + ".nieuw");
            }
            if (r == Result.UPDATED) plugin.getLogger().info(path + " is bijgewerkt naar de nieuwe versie.");
            String before = last.toString();
            if (r == Result.EDITED) last.put(path + ".nieuw", print(jar)); else last.put(path, print(jar));
            if (!last.toString().equals(before)) {
                StringBuilder sb = new StringBuilder();
                last.forEach((p, h) -> sb.append(h).append(' ').append(p).append('\n'));
                write(memory, sb.toString());
            }
            return r;
        } catch (IOException | RuntimeException e) {
            plugin.getLogger().warning(path + " bijwerken: " + e);
            return Result.SAME;
        }
    }

    /** @param last what this plugin wrote the last time (null = not known); @param old the file equals an earlier version */
    static Result decide(String disk, String jar, String last, boolean old) {
        if (disk == null) return Result.NEW;
        String now = print(disk);
        if (now.equals(print(jar))) return Result.SAME;
        return old || now.equals(last) ? Result.UPDATED : Result.EDITED;
    }

    static Map<String, String> parse(String text) {
        Map<String, String> out = new LinkedHashMap<>();
        for (String l : text.split("\\R")) {
            int i = l.indexOf(' ');
            if (i > 0 && !l.startsWith("#")) out.put(l.substring(i + 1), l.substring(0, i));
        }
        return out;
    }

    static String print(String text) {
        if (text == null) return "-";
        try { return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-1").digest(text.replace("\r\n", "\n").getBytes(StandardCharsets.UTF_8))); }
        catch (NoSuchAlgorithmException e) { throw new IllegalStateException(e); }
    }

    private static String read(Plugin plugin, String path) throws IOException {
        try (InputStream in = plugin.getResource(path)) { return in == null ? null : new String(in.readAllBytes(), StandardCharsets.UTF_8); }
    }

    private static void write(File f, String text) throws IOException {
        Files.createDirectories(f.getParentFile().toPath());
        Files.writeString(f.toPath(), text);
    }
}
