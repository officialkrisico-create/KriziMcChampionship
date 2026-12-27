package nl.kmc.kmccore.checklist;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * The test cases of {@code docs/TESTEN.md} (open, failed or doubtful) and {@code docs/TESTEN-GESLAAGD.md} (passed), per heading, so
 * {@code /kmctestlist} can show what is still to test. A case is a line {@code - [ ] ...}; the mark says where it stands:
 * a space = open, {@code X} = failed, {@code V} = passed, anything else ({@code ?}, {@code G}) = doubtful. No Bukkit, so it is unit-testable.
 */
public final class TestCases {

    /** One heading with its cases. Several headings with the same title (a game has a setup and a features part) are merged. */
    public static final class Section {
        private final String title;
        private int open, failed, doubtful, passed;
        private final List<String> openItems = new ArrayList<>();

        Section(String title) { this.title = title; }

        public String title()           { return title; }
        public int open()               { return open; }
        public int failed()             { return failed; }
        public int doubtful()           { return doubtful; }
        public int passed()             { return passed; }
        /** Everything not passed yet. */
        public int todo()               { return open + failed + doubtful; }
        /** The cases not passed yet, as short plain text (failed and doubtful ones start with their mark). */
        public List<String> items()     { return openItems; }
    }

    private final Map<String, Section> sections = new LinkedHashMap<>();

    /** Adds the cases of one file; call it for TESTEN.md and for TESTEN-GESLAAGD.md. */
    public TestCases add(String markdown) {
        if (markdown == null) return this;
        String heading = "(zonder kopje)";
        for (String raw : markdown.split("\r?\n")) {
            String line = raw.strip();
            if (line.startsWith("#")) {
                String t = line.replaceFirst("^#+\\s*", "").strip();
                if (!t.isEmpty()) heading = t;
                continue;
            }
            if (line.length() < 6 || !line.startsWith("- [") || line.charAt(4) != ']') continue;
            char mark = line.charAt(3);
            final String h = heading;
            Section s = sections.computeIfAbsent(key(h), k -> new Section(cleanTitle(h)));
            String text = shorten(line.substring(5).strip());
            switch (Character.toUpperCase(mark)) {
                case ' ' -> { s.open++; s.openItems.add(text); }
                case 'V' -> s.passed++;
                case 'X' -> { s.failed++; s.openItems.add("[X] " + text); }
                default -> { s.doubtful++; s.openItems.add("[" + mark + "] " + text); }
            }
        }
        return this;
    }

    public List<Section> sections() { return new ArrayList<>(sections.values()); }

    /** Sections that still have something to do, biggest first. */
    public List<Section> withWork() {
        List<Section> out = new ArrayList<>();
        for (Section s : sections.values()) if (s.todo() > 0) out.add(s);
        out.sort((a, b) -> Integer.compare(b.todo(), a.todo()));
        return out;
    }

    /** Sections whose title matches what somebody typed ("quake", "block party", "hitw"): same letters ignoring case, spaces and punctuation, or contained in it. */
    public List<Section> find(String what) {
        String flat = flat(what);
        List<Section> out = new ArrayList<>();
        if (flat.isEmpty()) return out;
        for (Section s : sections.values()) if (flat(s.title).contains(flat)) out.add(s);
        return out;
    }

    public int totalTodo()   { return sections.values().stream().mapToInt(Section::todo).sum(); }
    public int totalFailed() { return sections.values().stream().mapToInt(Section::failed).sum(); }
    public int totalPassed() { return sections.values().stream().mapToInt(Section::passed).sum(); }

    private static String key(String heading) { return flat(cleanTitle(heading)); }

    /** "Spleef (modifiers)" and "Spleef" stay separate headings, but the part in `backticks` and trailing spaces never matter. */
    private static String cleanTitle(String heading) { return heading.replace("`", "").replace("*", "").strip(); }

    static String flat(String s) {
        if (s == null) return "";
        StringBuilder sb = new StringBuilder();
        for (char c : s.toLowerCase(Locale.ROOT).toCharArray()) if (Character.isLetterOrDigit(c)) sb.append(c);
        return sb.toString();
    }

    private static String shorten(String text) {
        String t = text.replace("**", "").replace("`", "");
        return t.length() > 160 ? t.substring(0, 157) + "..." : t;
    }
}
