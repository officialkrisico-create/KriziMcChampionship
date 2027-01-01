package nl.kmc.kmccore.lang;

import nl.kmc.kmccore.KMCCore;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.HashMap;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The fixed texts of the menus, the ceremony and the host. The Dutch text stands in the code and is the key at the same time: {@code t("&7Ronde: &e{0}", round)}. For a
 * player who chose English the line is looked up in {@code lang/menus.en.txt}. {@code MenuTextsTest} fails when a text has no translation.
 *
 * <p>Whose language it is follows from who is doing something: the click listener and every command run inside {@link #as}. Code that opens a
 * menu by itself (an NPC, a timer) does that too. Messages that go to several players use the keys of {@link LanguageManager} instead.
 */
public final class Texts {

    private static final Pattern SLOT = Pattern.compile("\\{(\\d)}");
    private static final Pattern NUMBER = Pattern.compile("\\d+");

    private static final ThreadLocal<Boolean> ENGLISH = ThreadLocal.withInitial(() -> false);
    private static volatile Map<String, String> english = Map.of();

    private Texts() { }

    /** Reads the translations from the jar, and on top of that the server's own version in the data folder if there is one. */
    public static void load(KMCCore plugin) {
        Map<String, String> all = new HashMap<>();
        for (String name : new String[]{"lang/menus.en.txt", "lang/host.en.txt"}) {
            try (var in = plugin.getResource(name)) {
                if (in != null) all.putAll(parse(new java.io.InputStreamReader(in, StandardCharsets.UTF_8)));
                var own = plugin.getDataFolder().toPath().resolve(name);
                if (Files.isRegularFile(own)) all.putAll(parse(Files.newBufferedReader(own, StandardCharsets.UTF_8)));
            } catch (IOException e) {
                plugin.getLogger().warning("Could not read the English texts in " + name + ": " + e.getMessage());
            }
        }
        english = all;
    }

    static Map<String, String> parse(Reader from) throws IOException {
        Map<String, String> out = new HashMap<>();
        try (BufferedReader r = new BufferedReader(from)) {
            for (String l; (l = r.readLine()) != null; ) {
                int i = l.indexOf(" => ");
                if (i > 0 && !l.startsWith("# ")) out.put(l.substring(0, i), l.substring(i + 4));
            }
        }
        return out;
    }

    /** The line of an action on the card of a game ("+5 ptn — ...") is put together from its label in the language files. */
    static void action(String nl, String en) { if (nl != null && en != null) english.put("+{0} ptn — " + nl, "+{0} pts — " + en); }

    /** A name from the language files that also turns up inside what the host says. */
    static void pair(String nl, String en) { if (nl != null && en != null) english.put(nl, en); }

    static void use(Map<String, String> translations) { english = translations; }

    /** Runs something in the language of this player; the console gets Dutch. */
    public static void as(CommandSender who, Runnable what) {
        as(who instanceof Player p && english(p), what);
    }

    /** One text (or list, or card) in both languages, for messages that go to everybody. */
    public record Both<T>(T nl, T en) {
        public T of(Player p) { return english(p) ? en : nl; }
    }

    public static <T> Both<T> both(java.util.function.Supplier<T> what) {
        Object[] out = new Object[2];
        as(false, () -> out[0] = what.get());
        as(true, () -> out[1] = what.get());
        @SuppressWarnings("unchecked") Both<T> b = new Both<>((T) out[0], (T) out[1]);
        return b;
    }

    /** Chat lines for everybody in their own language; the console gets Dutch. */
    public static void broadcast(Both<java.util.List<String>> lines) {
        for (Player p : org.bukkit.Bukkit.getOnlinePlayers()) lines.of(p).forEach(p::sendMessage);
        lines.nl().forEach(org.bukkit.Bukkit.getConsoleSender()::sendMessage);
    }

    /** One chat line for everybody in their own language, {@code &} colours allowed. */
    public static void say(String dutch, Object... args) {
        broadcast(both(() -> java.util.List.of(nl.kmc.kmccore.util.MessageUtil.color(t(dutch, args)))));
    }

    public static boolean english(Player p) {
        return KMCCore.getInstance() != null && "en".equals(KMCCore.getInstance().getLanguageManager().getLanguage(p.getUniqueId()));
    }

    public static void inEnglish(Runnable what) { as(true, what); }

    static void as(boolean en, Runnable what) {
        boolean before = ENGLISH.get();
        ENGLISH.set(en);
        try { what.run(); }
        finally { ENGLISH.set(before); }
    }

    /** The text in the language of whoever is busy now, with {0}, {1}... filled in. */
    public static String t(String dutch, Object... args) {
        String text = ENGLISH.get() ? english.getOrDefault(dutch, dutch) : dutch;
        if (args.length == 0) return text;
        Matcher m = SLOT.matcher(text);
        StringBuilder out = new StringBuilder();
        while (m.find()) {
            int i = m.group(1).charAt(0) - '0';
            m.appendReplacement(out, Matcher.quoteReplacement(i < args.length ? String.valueOf(args[i]) : m.group()));
        }
        return m.appendTail(out).toString();
    }

    /** For a text that comes from somewhere else, like the goal of a game: translated when it is known, also with a number in it. */
    public static String known(String dutch) {
        if (dutch == null || !ENGLISH.get() || english.containsKey(dutch)) return dutch == null ? null : t(dutch);
        Matcher m = NUMBER.matcher(dutch);
        if (!m.find()) return dutch;
        java.util.List<Object> numbers = new java.util.ArrayList<>();
        String all = NUMBER.matcher(dutch).replaceAll(n -> { numbers.add(n.group()); return "{" + (numbers.size() - 1) + "}"; });
        if (english.containsKey(all)) return t(all, numbers.toArray());
        String key = dutch.substring(0, m.start()) + "{0}" + dutch.substring(m.end());
        return english.containsKey(key) ? t(key, m.group()) : dutch;
    }
}
