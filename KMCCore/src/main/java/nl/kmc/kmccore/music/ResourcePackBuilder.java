package nl.kmc.kmccore.music;

import java.io.File;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

/**
 * Builds the KMC resource pack from a folder, so music (and other sounds) can be played without any manual zip work.
 *
 * <p>Put {@code .ogg} files in {@code <pack>/sounds/} (the file name is the sound: {@code quake_craft.ogg} becomes
 * {@code kmc:music.quake_craft}) and optionally an {@code icon.png} and a folder {@code assets/} that is copied into the pack as it is
 * (your own textures and models). {@link #build} writes {@code kmc-pack.zip} with a generated {@code pack.mcmeta} and
 * {@code assets/kmc/sounds.json} and {@code kmc-pack.sha1}. No Bukkit, so it is unit-testable.
 */
public final class ResourcePackBuilder {

    public static final String NAMESPACE = "kmc";
    public static final String ZIP_NAME = "kmc-pack.zip";
    public static final String SHA1_NAME = "kmc-pack.sha1";

    private ResourcePackBuilder() { }

    /** What a build made. */
    public record Result(File zip, String sha1, List<String> sounds, List<String> warnings) {}

    /** A file name safe as a sound id: lower case letters, digits and '_' ("Quake Craft!.ogg" becomes "quake_craft"); null when nothing is left. */
    public static String soundId(String fileName) {
        String base = fileName.toLowerCase(Locale.ROOT);
        int dot = base.lastIndexOf('.');
        if (dot > 0) base = base.substring(0, dot);
        StringBuilder sb = new StringBuilder();
        for (char c : base.toCharArray()) {
            if ((c >= 'a' && c <= 'z') || (c >= '0' && c <= '9')) sb.append(c);
            else if (sb.length() > 0 && sb.charAt(sb.length() - 1) != '_') sb.append('_');
        }
        String s = sb.toString();
        while (s.endsWith("_")) s = s.substring(0, s.length() - 1);
        return s.isEmpty() ? null : s;
    }

    /** The prefix of the file name of a pre-recorded host line: {@code host_<id>.ogg} becomes the event {@code kmc:host.<id>} in the voice category. */
    public static final String HOST_PREFIX = "host_";

    /**
     * The generated sounds.json for the given sound ids: event {@code music.<id>} streams {@code kmc:music/<id>}; a host voice line
     * ({@code host_<id>}) becomes the short, non-streamed event {@code host.<id>} in the voice category.
     */
    public static String soundsJson(List<String> ids) {
        StringBuilder sb = new StringBuilder("{\n");
        for (int i = 0; i < ids.size(); i++) {
            String id = ids.get(i);
            if (id.startsWith(HOST_PREFIX) && id.length() > HOST_PREFIX.length()) {
                sb.append("  \"host.").append(id.substring(HOST_PREFIX.length())).append("\": {\"category\": \"voice\", \"sounds\": [{\"name\": \"")
                  .append(NAMESPACE).append(":music/").append(id).append("\"}]}");
            } else {
                sb.append("  \"music.").append(id).append("\": {\"category\": \"music\", \"sounds\": [{\"name\": \"")
                  .append(NAMESPACE).append(":music/").append(id).append("\", \"stream\": true}]}");
            }
            sb.append(i + 1 < ids.size() ? ",\n" : "\n");
        }
        return sb.append("}\n").toString();
    }

    public static String packMcmeta(int packFormat, String description) {
        return "{\n  \"pack\": {\n    \"pack_format\": " + packFormat + ",\n    \"description\": \""
                + description.replace("\\", "\\\\").replace("\"", "\\\"") + "\"\n  }\n}\n";
    }

    /** Hex SHA-1 → the 20 bytes {@code Player#setResourcePack} wants; null when it is not a 40-digit hex string. */
    public static byte[] sha1Bytes(String hex) {
        if (hex == null || !hex.trim().matches("[0-9a-fA-F]{40}")) return null;
        String h = hex.trim();
        byte[] out = new byte[20];
        for (int i = 0; i < 20; i++) out[i] = (byte) Integer.parseInt(h.substring(i * 2, i * 2 + 2), 16);
        return out;
    }

    public static String sha1Hex(File file) throws IOException {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-1");
            byte[] digest = md.digest(Files.readAllBytes(file.toPath()));
            StringBuilder sb = new StringBuilder();
            for (byte b : digest) sb.append(String.format("%02x", b));
            return sb.toString();
        } catch (NoSuchAlgorithmException e) {
            throw new IOException(e);
        }
    }

    /** Builds the pack from {@code dir} (see the class comment). Throws when there is nothing to put in it. */
    public static Result build(File dir, int packFormat, String description) throws IOException {
        File soundsDir = new File(dir, "sounds");
        File[] oggs = soundsDir.isDirectory() ? soundsDir.listFiles((d, n) -> n.toLowerCase(Locale.ROOT).endsWith(".ogg")) : null;
        File assets = new File(dir, "assets");
        if ((oggs == null || oggs.length == 0) && !assets.isDirectory())
            throw new IOException("Geen .ogg-bestanden in " + soundsDir.getPath() + " (en geen map assets/): er valt niets in de pack te stoppen.");

        List<String> warnings = new ArrayList<>();
        List<String> ids = new ArrayList<>();
        List<File> sources = new ArrayList<>();
        if (oggs != null) {
            Arrays.sort(oggs, Comparator.comparing(File::getName));
            for (File f : oggs) {
                String id = soundId(f.getName());
                if (id == null) { warnings.add("Bestandsnaam niet bruikbaar: " + f.getName()); continue; }
                if (ids.contains(id)) { warnings.add(f.getName() + " heeft dezelfde naam als een ander bestand (" + id + "), overgeslagen."); continue; }
                ids.add(id);
                sources.add(f);
            }
        }

        File zip = new File(dir, ZIP_NAME);
        try (OutputStream os = Files.newOutputStream(zip.toPath()); ZipOutputStream out = new ZipOutputStream(os)) {
            put(out, "pack.mcmeta", packMcmeta(packFormat, description).getBytes(StandardCharsets.UTF_8));
            File icon = new File(dir, "icon.png");
            if (icon.isFile()) put(out, "pack.png", Files.readAllBytes(icon.toPath()));
            if (!ids.isEmpty()) put(out, "assets/" + NAMESPACE + "/sounds.json", soundsJson(ids).getBytes(StandardCharsets.UTF_8));
            for (int i = 0; i < ids.size(); i++)
                put(out, "assets/" + NAMESPACE + "/sounds/music/" + ids.get(i) + ".ogg", Files.readAllBytes(sources.get(i).toPath()));
            if (assets.isDirectory()) copyTree(out, assets, "assets", ids.isEmpty() ? null : "assets/" + NAMESPACE + "/sounds.json", warnings);
        }
        String sha1 = sha1Hex(zip);
        Files.writeString(new File(dir, SHA1_NAME).toPath(), sha1 + "\n");
        return new Result(zip, sha1, List.copyOf(ids), warnings);
    }

    private static void copyTree(ZipOutputStream out, File folder, String prefix, String skipPath, List<String> warnings) throws IOException {
        File[] files = folder.listFiles();
        if (files == null) return;
        Arrays.sort(files, Comparator.comparing(File::getName));
        for (File f : files) {
            String path = prefix + "/" + f.getName();
            if (f.isDirectory()) copyTree(out, f, path, skipPath, warnings);
            else if (path.equals(skipPath)) warnings.add(path + " in assets/ is overgeslagen: de pack maakt zelf een sounds.json van sounds/*.ogg.");
            else put(out, path, Files.readAllBytes(f.toPath()));
        }
    }

    private static void put(ZipOutputStream out, String name, byte[] data) throws IOException {
        ZipEntry e = new ZipEntry(name);
        e.setTime(0);                                  // the same input gives the same zip, so the SHA-1 only changes when the content does
        out.putNextEntry(e);
        out.write(data);
        out.closeEntry();
    }
}
