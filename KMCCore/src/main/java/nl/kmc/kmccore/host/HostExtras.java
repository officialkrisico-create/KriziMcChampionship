package nl.kmc.kmccore.host;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import java.util.regex.Pattern;
import java.util.regex.PatternSyntaxException;

/**
 * The pure parts of the extra host features, none of which needs a server: personalities (a mood with its own remarks and voice pitch),
 * reactions to chat, the letter-by-letter reveal of the next game, the trailer cards and the id of a pre-recorded voice line.
 */
public final class HostExtras {

    private HostExtras() { }

    // ── 116: personalities ────────────────────────────────────────────────────

    /** A host mood: a talking-sound pitch and short remarks per moment ("intro", "results", "break", "chat", "reveal"). */
    public record Personality(String id, float pitch, Map<String, List<String>> lines) {

        /** A random remark for a moment; null when this mood has none. */
        public String remark(String moment, Random rnd) {
            List<String> l = lines.get(moment);
            return l == null || l.isEmpty() ? null : l.get(rnd.nextInt(l.size()));
        }
    }

    /**
     * Reads {@code personalities:} from host.yml (already plain maps): {@code id: {pitch: 1.2, intro: [..], results: [..]}}. A remark is a text or a
     * {@code {nl: .., en: ..}} map; {@code lang} picks the text (falling back to any). Entries without any remark are kept (the pitch still counts).
     */
    public static Map<String, Personality> parsePersonalities(Map<?, ?> in, String lang) {
        Map<String, Personality> out = new LinkedHashMap<>();
        if (in == null) return out;
        for (var e : in.entrySet()) {
            if (!(e.getValue() instanceof Map<?, ?> m)) continue;
            String id = String.valueOf(e.getKey()).toLowerCase(Locale.ROOT);
            float pitch = m.get("pitch") instanceof Number n ? n.floatValue() : 1.0f;
            Map<String, List<String>> lines = new LinkedHashMap<>();
            for (var f : m.entrySet()) {
                String key = String.valueOf(f.getKey());
                if (key.equals("pitch") || !(f.getValue() instanceof List<?> l)) continue;
                List<String> texts = new ArrayList<>();
                for (Object o : l) {
                    String t = text(o, lang);
                    if (t != null && !t.isBlank()) texts.add(t);
                }
                lines.put(key, texts);
            }
            out.put(id, new Personality(id, Math.max(0.5f, Math.min(2.0f, pitch)), lines));
        }
        return out;
    }

    private static String text(Object o, String lang) {
        if (o instanceof String s) return s;
        if (o instanceof Map<?, ?> m) {
            Object v = m.get(lang);
            if (v == null) v = m.values().stream().findFirst().orElse(null);
            return v == null ? null : String.valueOf(v);
        }
        return null;
    }

    /** The mood for a session: the configured id, "random" for any of them, "none"/unknown for no mood (null). */
    public static Personality choose(Map<String, Personality> all, String configured, Random rnd) {
        if (all.isEmpty() || configured == null) return null;
        String c = configured.trim().toLowerCase(Locale.ROOT);
        if (c.equals("none") || c.isEmpty()) return null;
        if (c.equals("random")) return new ArrayList<>(all.values()).get(rnd.nextInt(all.size()));
        return all.get(c);
    }

    // ── 117: reacting to chat ─────────────────────────────────────────────────

    /** One reaction: a regular expression on the chat message and the replies to pick from ({player} is the writer). */
    public record Reaction(Pattern pattern, List<String> replies) {}

    /** Reads {@code chat-reactions.rules:} ({@code - {match: "regex", replies: [..]}}); an invalid regular expression is skipped. */
    public static List<Reaction> parseReactions(List<?> in, String lang) {
        List<Reaction> out = new ArrayList<>();
        if (in == null) return out;
        for (Object o : in) {
            if (!(o instanceof Map<?, ?> m) || !(m.get("match") instanceof String rx) || !(m.get("replies") instanceof List<?> rl)) continue;
            List<String> replies = new ArrayList<>();
            for (Object r : rl) { String t = text(r, lang); if (t != null && !t.isBlank()) replies.add(t); }
            if (replies.isEmpty()) continue;
            try { out.add(new Reaction(Pattern.compile(rx, Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE), replies)); }
            catch (PatternSyntaxException ignored) { }
        }
        return out;
    }

    /** A reply to a chat message: the first rule that matches decides, then a random reply of it; null when nothing matches. */
    public static String reactTo(List<Reaction> rules, String message, String player, Random rnd) {
        if (message == null) return null;
        for (Reaction r : rules) {
            if (r.pattern().matcher(message).find())
                return r.replies().get(rnd.nextInt(r.replies().size())).replace("{player}", player == null ? "" : player);
        }
        return null;
    }

    /** True when the reaction may happen now: off cool-down and the dice say yes. */
    public static boolean mayReact(long nowMs, long lastMs, long cooldownMs, double chance, Random rnd) {
        return nowMs - lastMs >= cooldownMs && rnd.nextDouble() < chance;
    }

    // ── 118: the reveal of the next game ──────────────────────────────────────

    /** The frames of a reveal: the name uncovers letter by letter ("S _ _ _ _ _" ... "SPLEEF"); spaces stay visible. */
    public static List<String> revealFrames(String name) {
        String plain = name == null ? "" : name.replaceAll("§.", "").trim();
        List<String> out = new ArrayList<>();
        for (int shown = 0; shown <= plain.length(); shown++) {
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < plain.length(); i++) {
                char c = plain.charAt(i);
                if (c == ' ') sb.append("  ");
                else if (i < shown) sb.append("§f§l").append(c).append(' ');
                else sb.append("§8_ ");
            }
            out.add(sb.toString().stripTrailing());
        }
        return out;
    }

    // ── 120: the trailer ──────────────────────────────────────────────────────

    /** One title card of a trailer. */
    public record Card(String title, String subtitle) {}

    /**
     * The cards of a game trailer: the name, the one-sentence goal, up to {@code maxRules} rules (each as a card) and the duration; empty parts are left out.
     * {@code custom} (the lines of {@code games.<id>.trailer} in host.yml) replace the rules when there are any.
     */
    public static List<Card> trailer(String name, String objective, List<String> rules, String duration, List<String> custom, int maxRules) {
        List<Card> out = new ArrayList<>();
        out.add(new Card("§6§l" + name, ""));
        if (objective != null && !objective.isBlank()) out.add(new Card("§e" + objective, ""));
        List<String> body = custom != null && !custom.isEmpty() ? custom : rules == null ? List.of() : rules;
        for (int i = 0; i < Math.min(Math.max(0, maxRules), body.size()); i++) out.add(new Card("§f" + body.get(i), ""));
        if (duration != null && !duration.isBlank()) out.add(new Card("§7" + duration, ""));
        return out;
    }

    // ── voice lines ───────────────────────────────────────────────────────────

    /** The text of a line as it is voiced: no colour codes, whitespace collapsed, trimmed. */
    public static String voicePlain(String text) {
        return text == null ? "" : text.replaceAll("§.", "").replaceAll("\\s+", " ").trim();
    }

    /** The id of the pre-recorded voice for a line: the first 12 hex digits of sha1("lang|plain text"). The sound file is {@code host_<id>.ogg}. */
    public static String voiceId(String lang, String text) {
        try {
            byte[] d = MessageDigest.getInstance("SHA-1").digest((lang.toLowerCase(Locale.ROOT) + "|" + voicePlain(text)).getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < 6; i++) sb.append(String.format("%02x", d[i]));
            return sb.toString();
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
