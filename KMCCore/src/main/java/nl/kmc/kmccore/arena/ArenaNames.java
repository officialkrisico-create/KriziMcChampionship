package nl.kmc.kmccore.arena;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Names of arenas and worlds: safe to use as folder and world names whatever an admin types, deterministic (the same
 * game and arena always give the same world), and a forgiving way to find a game from what somebody types
 * ({@code kk} for {@code knockout_kings}). No Bukkit.
 */
public final class ArenaNames {

    private ArenaNames() { }

    /** The arena of a game that is set up by the game's own commands. */
    public static final String MAIN = "main";

    public static final String WORLD_PREFIX = "kmc_";

    /** Lower case letters, digits, '_' and '-', never longer than 32; null when nothing usable is left. */
    public static String clean(String raw) {
        if (raw == null) return null;
        StringBuilder sb = new StringBuilder();
        for (char c : raw.trim().toLowerCase(Locale.ROOT).toCharArray()) {
            if ((c >= 'a' && c <= 'z') || (c >= '0' && c <= '9') || c == '-') sb.append(c);
            else if (sb.length() > 0 && sb.charAt(sb.length() - 1) != '_') sb.append('_');
        }
        String s = sb.toString();
        while (s.startsWith("_") || s.startsWith("-")) s = s.substring(1);
        while (s.endsWith("_")) s = s.substring(0, s.length() - 1);
        if (s.length() > 32) s = s.substring(0, 32);
        return s.isEmpty() ? null : s;
    }

    /** An arena id an admin may use: cleaned, and not one of the names the system keeps for itself. */
    public static String arenaId(String raw) {
        String c = clean(raw);
        if (c == null || c.startsWith("_") || c.equals("removed") || c.equals("backups")) return null;
        return c;
    }

    /** {@code kmc_knockout_kings} for the main arena, {@code kmc_knockout_kings_big} for another one. */
    public static String worldName(String gameId, String arenaId) {
        String g = clean(gameId), a = clean(arenaId);
        if (g == null) throw new IllegalArgumentException("geen geldig game-id: " + gameId);
        return WORLD_PREFIX + g + (a == null || a.equals(MAIN) ? "" : "_" + a);
    }

    public record Match(String id, List<String> candidates) {
        public boolean found() { return id != null; }
        public boolean ambiguous() { return id == null && !candidates.isEmpty(); }
    }

    /**
     * Finds a game from what was typed: the exact id; the id without underscores or the initials of its words
     * ({@code sg}) or of its display name; then a prefix of the id or the display name. The first group that matches
     * wins; when it has more than one game the answer is ambiguous (never a random pick).
     */
    public static Match resolveGame(String token, Map<String, String> displayNamesById) {
        String t = token == null ? "" : token.trim().toLowerCase(Locale.ROOT);
        if (t.isEmpty()) return new Match(null, List.of());
        List<Set<String>> tiers = List.of(new LinkedHashSet<>(), new LinkedHashSet<>(), new LinkedHashSet<>());
        String flat = t.replace("_", "").replace("-", "").replace(" ", "");
        for (var en : displayNamesById.entrySet()) {
            String id = en.getKey().toLowerCase(Locale.ROOT);
            String name = en.getValue() == null ? "" : en.getValue().toLowerCase(Locale.ROOT);
            String idFlat = id.replace("_", "").replace("-", "");
            String nameFlat = name.replace(" ", "").replace("_", "").replace("-", "");
            if (id.equals(t)) tiers.get(0).add(en.getKey());
            if (idFlat.equals(flat) || nameFlat.equals(flat) || initials(id, "[_-]").equals(flat) || initials(name, "[ _-]+").equals(flat))
                tiers.get(1).add(en.getKey());
            if (idFlat.startsWith(flat) || nameFlat.startsWith(flat) || wordStarts(id, flat) || wordStarts(name, flat)) tiers.get(2).add(en.getKey());
        }
        for (Set<String> tier : tiers) {
            if (tier.size() == 1) return new Match(tier.iterator().next(), List.of());
            if (tier.size() > 1) return new Match(null, new ArrayList<>(tier));
        }
        return new Match(null, List.of());
    }

    /** True when one of the words (split on space, _ and -) starts with {@code flat}. */
    private static boolean wordStarts(String s, String flat) {
        for (String w : s.split("[ _-]+")) if (!w.isEmpty() && w.startsWith(flat)) return true;
        return false;
    }

    private static String initials(String s, String splitRegex) {
        StringBuilder sb = new StringBuilder();
        for (String part : s.split(splitRegex)) if (!part.isEmpty()) sb.append(part.charAt(0));
        return sb.toString();
    }
}
