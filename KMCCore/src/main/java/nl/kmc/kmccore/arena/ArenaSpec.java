package nl.kmc.kmccore.arena;

import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.serialization.ConfigurationSerializable;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * Reads the arena of a game out of its config without knowing anything about that game: copies the arena sections,
 * recognises locations ({@code x, y, z}) and regions ({@code x1..z2}) wherever they sit, finds the world name,
 * derives the bounds and a summary, and fingerprints the whole thing so a change can be told from a re-save.
 * The tree is plain maps and lists, so all of it is testable without a server.
 */
public final class ArenaSpec {

    private ArenaSpec() { }

    /** Where the games keep their arena data; a game may name its own sections. */
    public static final List<String> DEFAULT_SECTIONS = List.of("arena", "course", "maps", "circuits", "world", "block-party.arena");

    public record Point(String path, double x, double y, double z, float yaw, float pitch) { }

    // ── Copying ───────────────────────────────────────────────────────────────

    /** The arena sections as plain data for analysis (serializable objects such as Location become maps). */
    public static Map<String, Object> extract(ConfigurationSection root, List<String> sections) {
        Map<String, Object> out = new LinkedHashMap<>();
        if (root == null) return out;
        for (String s : sections) {
            Object o = root.get(s);
            if (o != null) out.put(s, normalize(o));
        }
        return out;
    }

    /** The same sections with the objects kept, for writing a snapshot or putting an arena back. */
    public static Map<String, Object> extractRaw(ConfigurationSection root, List<String> sections) {
        Map<String, Object> out = new LinkedHashMap<>();
        if (root == null) return out;
        for (String s : sections) {
            Object o = root.get(s);
            if (o != null) out.put(s, raw(o));
        }
        return out;
    }

    private static Object raw(Object o) {
        if (o instanceof ConfigurationSection cs) {
            Map<String, Object> m = new LinkedHashMap<>();
            for (var en : cs.getValues(false).entrySet()) m.put(en.getKey(), raw(en.getValue()));
            return m;
        }
        if (o instanceof Map<?, ?> map) {
            Map<String, Object> m = new LinkedHashMap<>();
            for (var en : map.entrySet()) m.put(String.valueOf(en.getKey()), raw(en.getValue()));
            return m;
        }
        if (o instanceof List<?> l) {
            List<Object> out = new ArrayList<>();
            for (Object e : l) out.add(raw(e));
            return out;
        }
        return o;
    }

    static Object normalize(Object o) {
        if (o instanceof ConfigurationSerializable cs && !(o instanceof ConfigurationSection)) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("==", o.getClass().getName());
            for (var en : cs.serialize().entrySet()) m.put(en.getKey(), normalize(en.getValue()));
            return m;
        }
        if (o instanceof ConfigurationSection cs) {
            Map<String, Object> m = new LinkedHashMap<>();
            for (var en : cs.getValues(false).entrySet()) m.put(en.getKey(), normalize(en.getValue()));
            return m;
        }
        if (o instanceof Map<?, ?> map) {
            Map<String, Object> m = new LinkedHashMap<>();
            for (var en : map.entrySet()) m.put(String.valueOf(en.getKey()), normalize(en.getValue()));
            return m;
        }
        if (o instanceof List<?> l) {
            List<Object> out = new ArrayList<>();
            for (Object e : l) out.add(normalize(e));
            return out;
        }
        return o;
    }

    /** Puts raw sections into a config: each section is replaced as a whole, nothing else is touched. */
    @SuppressWarnings("unchecked")
    public static void apply(Map<String, Object> rawSections, ConfigurationSection target) {
        for (var en : rawSections.entrySet()) {
            target.set(en.getKey(), null);
            Object v = en.getValue();
            if (v instanceof Map<?, ?> m) target.createSection(en.getKey(), (Map<String, Object>) m);
            else target.set(en.getKey(), v);
        }
    }

    // ── Reading ───────────────────────────────────────────────────────────────

    private static Double num(Object o) { return o instanceof Number n ? n.doubleValue() : null; }

    private static boolean has(Map<?, ?> m, String... keys) {
        for (String k : keys) if (num(m.get(k)) == null) return false;
        return true;
    }

    /** Every location in the tree (a map with numeric x, y and z), with the path it was found at. */
    public static List<Point> points(Map<String, Object> tree) {
        List<Point> out = new ArrayList<>();
        walk(tree, "", out, null);
        return out;
    }

    /** Every region (x1, y1, z1, x2, y2, z2) as {x1, y1, z1, x2, y2, z2}. */
    public static List<double[]> regions(Map<String, Object> tree) {
        List<double[]> out = new ArrayList<>();
        walk(tree, "", null, out);
        return out;
    }

    private static void walk(Object o, String path, List<Point> pts, List<double[]> regs) {
        if (o instanceof Map<?, ?> m) {
            if (has(m, "x1", "y1", "z1", "x2", "y2", "z2")) {
                if (regs != null) regs.add(new double[]{num(m.get("x1")), num(m.get("y1")), num(m.get("z1")), num(m.get("x2")), num(m.get("y2")), num(m.get("z2"))});
                return;
            }
            if (has(m, "x", "y", "z")) {
                if (pts != null) {
                    Double yaw = num(m.get("yaw")), pitch = num(m.get("pitch"));
                    pts.add(new Point(path, num(m.get("x")), num(m.get("y")), num(m.get("z")),
                            yaw == null ? 0f : yaw.floatValue(), pitch == null ? 0f : pitch.floatValue()));
                }
                return;
            }
            for (var en : m.entrySet()) walk(en.getValue(), path.isEmpty() ? String.valueOf(en.getKey()) : path + "." + en.getKey(), pts, regs);
        } else if (o instanceof List<?> l) {
            int i = 0;
            for (Object e : l) walk(e, path + "[" + (i++) + "]", pts, regs);
        }
    }

    private static boolean worldKey(String k) {
        return k.equals("world") || k.equals("world-name") || k.equals("template-name") || k.equals("template-world");
    }

    /** The first world name the arena data mentions, or null. */
    public static String findWorld(Map<String, Object> tree) {
        return findWorld(tree, "");
    }

    private static String findWorld(Object o, String key) {
        if (o instanceof String s) return worldKey(key) && !s.isBlank() ? s.trim() : null;
        if (o instanceof Map<?, ?> m) {
            // a section called "world" with a name inside is still the arena's world data, the name is what we want
            for (var en : m.entrySet()) {
                String w = findWorld(en.getValue(), String.valueOf(en.getKey()));
                if (w != null) return w;
            }
        } else if (o instanceof List<?> l) {
            for (Object e : l) { String w = findWorld(e, key); if (w != null) return w; }
        }
        return null;
    }

    private static boolean nonEmptyList(Object o) {
        if (o instanceof List<?> l) return !l.isEmpty();
        if (o instanceof Map<?, ?> m) { for (Object v : m.values()) if (nonEmptyList(v)) return true; }
        return false;
    }

    /**
     * True when there is an arena in the data: a location or region, a filled list or a world name — and it is not
     * just the shipped default.
     */
    public static boolean meaningful(Map<String, Object> tree, String defaultHash) {
        if (tree.isEmpty()) return false;
        if (defaultHash != null && defaultHash.equals(hash(tree))) return false;
        return !points(tree).isEmpty() || !regions(tree).isEmpty() || nonEmptyList(tree) || findWorld(tree) != null;
    }

    /** Block bounds around everything in the tree plus {@code margin}: {minX, minY, minZ, maxX, maxY, maxZ}, or null. */
    public static int[] bounds(Map<String, Object> tree, int margin) {
        double[] b = null;
        for (Point p : points(tree)) b = grow(b, p.x(), p.y(), p.z());
        for (double[] r : regions(tree)) { b = grow(b, r[0], r[1], r[2]); b = grow(b, r[3], r[4], r[5]); }
        if (b == null) return null;
        return new int[]{(int) Math.floor(b[0]) - margin, (int) Math.floor(b[1]) - margin, (int) Math.floor(b[2]) - margin,
                (int) Math.ceil(b[3]) + margin, (int) Math.ceil(b[4]) + margin, (int) Math.ceil(b[5]) + margin};
    }

    private static double[] grow(double[] b, double x, double y, double z) {
        if (b == null) return new double[]{x, y, z, x, y, z};
        b[0] = Math.min(b[0], x); b[1] = Math.min(b[1], y); b[2] = Math.min(b[2], z);
        b[3] = Math.max(b[3], x); b[4] = Math.max(b[4], y); b[5] = Math.max(b[5], z);
        return b;
    }

    /** Counts for the overview: {@code points} (locations), {@code regions}, {@code spawns} (locations under a path with "spawn"). */
    public static Map<String, Integer> summary(Map<String, Object> tree) {
        Map<String, Integer> out = new LinkedHashMap<>();
        List<Point> pts = points(tree);
        int spawns = 0;
        for (Point p : pts) if (p.path().toLowerCase().contains("spawn")) spawns++;
        out.put("points", pts.size());
        out.put("regions", regions(tree).size());
        out.put("spawns", spawns);
        return out;
    }

    /** The place an admin is sent to: the first spawn if there is one, else the first location, else null. */
    public static Point firstPoint(Map<String, Object> tree) {
        List<Point> pts = points(tree);
        for (Point p : pts) if (p.path().toLowerCase().contains("spawn")) return p;
        return pts.isEmpty() ? null : pts.get(0);
    }

    // ── Fingerprint ───────────────────────────────────────────────────────────

    /** A stable fingerprint of the data: the same arena always gives the same text, whatever the key order. */
    public static String hash(Map<String, Object> tree) {
        StringBuilder sb = new StringBuilder();
        flatten(new TreeMap<>(tree), "", sb);
        try {
            byte[] d = MessageDigest.getInstance("SHA-1").digest(sb.toString().getBytes(StandardCharsets.UTF_8));
            StringBuilder hex = new StringBuilder();
            for (byte b : d) hex.append(String.format("%02x", b));
            return hex.toString();
        } catch (Exception e) { return Integer.toHexString(sb.toString().hashCode()); }
    }

    private static void flatten(Object o, String path, StringBuilder sb) {
        if (o instanceof Map<?, ?> m) {
            Map<String, Object> sorted = new TreeMap<>();
            for (var en : m.entrySet()) sorted.put(String.valueOf(en.getKey()), en.getValue());
            if (sorted.isEmpty()) sb.append(path).append("={}\n");
            for (var en : sorted.entrySet()) flatten(en.getValue(), path.isEmpty() ? en.getKey() : path + "." + en.getKey(), sb);
        } else if (o instanceof List<?> l) {
            if (l.isEmpty()) sb.append(path).append("=[]\n");
            int i = 0;
            for (Object e : l) flatten(e, path + "[" + (i++) + "]", sb);
        } else {
            sb.append(path).append('=').append(o).append('\n');
        }
    }
}
