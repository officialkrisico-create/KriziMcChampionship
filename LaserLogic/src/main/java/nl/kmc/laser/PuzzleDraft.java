package nl.kmc.laser;

import java.util.*;

/**
 * A puzzle that is being built in the editor ({@code /laser editor}): the same data as a puzzle in config.yml, as plain maps, so it is
 * parsed and checked by exactly the code the game uses ({@link PuzzleDef#parse}, {@link PuzzleDef#validate}). No Bukkit, so it is
 * unit-testable.
 */
public final class PuzzleDraft {

    private String id;
    private String difficulty;
    private int width, height;
    private int timeLimitSeconds;
    private Integer points;
    private final Map<String, Map<String, Object>> components = new LinkedHashMap<>();    // "x,y" -> component
    private final Set<String> walls = new LinkedHashSet<>();
    private final List<String> required = new ArrayList<>();

    private static final Set<String> TYPES = Set.of("EMITTER", "MIRROR", "SPLITTER", "ABSORBER", "FILTER", "RECEIVER", "MIXER", "TELEPORTER", "PRISM", "GATE");
    private String view;

    public PuzzleDraft(String id, String difficulty, int width, int height) {
        this.id = id;
        this.difficulty = difficulty.toUpperCase(Locale.ROOT);
        this.width = width;
        this.height = height;
        this.timeLimitSeconds = 120;
    }

    public String id() { return id; }

    public int width() { return width; }

    public int height() { return height; }

    /** A valid new draft, or an error text instead (id, difficulty and size are checked). */
    public static Object create(String id, String difficulty, int width, int height) {
        if (id == null || !id.matches("[a-zA-Z0-9_\\-]{2,32}")) return "De naam mag alleen letters, cijfers, _ en - bevatten (2 tot 32 tekens).";
        try { PuzzleDef.Difficulty.valueOf(difficulty.toUpperCase(Locale.ROOT)); }
        catch (IllegalArgumentException e) { return "Onbekende moeilijkheid (EASY, MEDIUM, HARD of EXPERT)."; }
        if (width < 3 || height < 3 || width > 25 || height > 25) return "De maat moet tussen 3 en 25 liggen.";
        return new PuzzleDraft(id, difficulty, width, height);
    }

    /** Copy of an existing puzzle to change; the board is read back into components and walls. */
    public static PuzzleDraft fromMap(Map<?, ?> m) {
        PuzzleDraft d = new PuzzleDraft(String.valueOf(m.get("id")), String.valueOf(m.get("difficulty")), 3, 3);
        if (m.get("size") instanceof List<?> s && s.size() >= 2 && s.get(0) instanceof Number a && s.get(1) instanceof Number b) {
            d.width = a.intValue();
            d.height = b.intValue();
        }
        if (m.get("view") != null) d.view = String.valueOf(m.get("view"));
        if (m.get("time-limit-seconds") instanceof Number n) d.timeLimitSeconds = n.intValue();
        if (m.get("points") instanceof Number n) d.points = n.intValue();
        if (m.get("walls") instanceof List<?> l) for (Object o : l) d.walls.add(String.valueOf(o).replace(" ", ""));
        if (m.get("components") instanceof List<?> l) {
            for (Object o : l) {
                if (!(o instanceof Map<?, ?> cm)) continue;
                Map<String, Object> copy = new LinkedHashMap<>();
                for (var e : cm.entrySet()) copy.put(String.valueOf(e.getKey()), e.getValue());
                if (copy.get("at") instanceof List<?> at && at.size() >= 2) d.components.put(at.get(0) + "," + at.get(1), copy);
            }
        }
        if (m.get("required") instanceof List<?> l) for (Object o : l) d.required.add(String.valueOf(o));
        return d;
    }

    // ── Editing ───────────────────────────────────────────────────────────────

    private boolean inside(int x, int y) { return x >= 0 && y >= 0 && x < width && y < height; }

    private static String key(int x, int y) { return x + "," + y; }

    /**
     * Puts a component (or a wall) on (x, y), replacing what was there. {@code options} are key=value pairs: dir, color, orient, rotatable,
     * id, unlocked-by, need-color, need-dir, pair (teleporters: the same name on two teleporters). Returns an error text, or null when it worked.
     */
    public String place(int x, int y, String type, List<String> options) {
        if (!inside(x, y)) return "Buiten het bord (0.." + (width - 1) + ", 0.." + (height - 1) + ").";
        String t = type.toUpperCase(Locale.ROOT);
        if (t.equals("WALL")) { clear(x, y); walls.add(key(x, y)); return null; }
        if (!TYPES.contains(t)) return "Onbekend onderdeel '" + type + "' (emitter, mirror, splitter, absorber, filter, receiver, mixer, teleporter, prism, gate of wall).";
        Map<String, Object> c = new LinkedHashMap<>();
        c.put("type", t);
        c.put("at", List.of(x, y));
        for (String opt : options) {
            int eq = opt.indexOf('=');
            if (eq <= 0) return "Gebruik sleutel=waarde, bijvoorbeeld dir=EAST (kreeg '" + opt + "').";
            String k = opt.substring(0, eq).toLowerCase(Locale.ROOT), v = opt.substring(eq + 1);
            switch (k) {
                case "dir", "color", "orient", "id", "unlocked-by", "need-color", "need-dir", "pair" -> c.put(k, v);
                case "rotatable" -> c.put(k, Boolean.parseBoolean(v));
                default -> { return "Onbekende optie '" + k + "' (dir, color, orient, rotatable, id, unlocked-by, need-color, need-dir, pair)."; }
            }
        }
        clear(x, y);
        components.put(key(x, y), c);
        return null;
    }

    public void clear(int x, int y) {
        components.remove(key(x, y));
        walls.remove(key(x, y));
    }

    public void setRequired(List<String> ids) { required.clear(); required.addAll(ids); }

    public void setTimeLimit(int seconds) { this.timeLimitSeconds = Math.max(10, seconds); }

    /** How it stands in the world: FLAT, WALL, FLOORS, or AUTO. Returns an error text, or null. */
    public String setView(String v) {
        try { view = PuzzleDef.View.valueOf(v.toUpperCase(Locale.ROOT)).name(); return null; }
        catch (IllegalArgumentException e) { return "Gebruik FLAT, WALL, FLOORS of AUTO."; }
    }

    public void setPoints(Integer points) { this.points = points; }

    // ── Output ────────────────────────────────────────────────────────────────

    /** The puzzle as the maps config.yml (and puzzles-custom.yml) holds them. */
    public Map<String, Object> toMap() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", id);
        m.put("difficulty", difficulty);
        m.put("size", List.of(width, height));
        m.put("time-limit-seconds", timeLimitSeconds);
        if (view != null) m.put("view", view);
        if (points != null) m.put("points", points);
        m.put("components", new ArrayList<>(components.values()));
        if (!walls.isEmpty()) m.put("walls", new ArrayList<>(walls));
        if (!required.isEmpty()) m.put("required", new ArrayList<>(required));
        return m;
    }

    /** Parses the draft with the game's own parser; problems are added to {@code problems}. */
    public PuzzleDef toDef(List<String> problems) {
        return PuzzleDef.parse(toMap(), points != null ? points : 100, timeLimitSeconds, problems);
    }

    /** Everything wrong with the draft (the game's own checks: parses, has an emitter and a receiver, has a solution, is not solved at the start). */
    public List<String> check() {
        List<String> problems = new ArrayList<>();
        PuzzleDef def = toDef(problems);
        if (def != null) problems.addAll(def.validate());
        return problems;
    }

    /** A picture of the board: a header with the x numbers, then one line per row with its y number. */
    public List<String> ascii() {
        List<String> out = new ArrayList<>();
        StringBuilder head = new StringBuilder("   ");
        for (int x = 0; x < width; x++) head.append(x % 10);
        out.add(head.toString());
        List<String> problems = new ArrayList<>();
        PuzzleDef def = toDef(problems);
        if (def == null) {                                   // the draft does not parse yet: show it cell by cell anyway
            LaserBoard b = new LaserBoard(width, height);
            for (String w : walls) { int[] p = parse(w); if (p != null && b.inside(p[0], p[1])) { LaserBoard.Comp c = new LaserBoard.Comp(); c.type = LaserBoard.Type.WALL; b.set(p[0], p[1], c); } }
            List<String> rows = b.toAscii();
            for (int y = 0; y < rows.size(); y++) out.add(String.format("%2d ", y) + rows.get(y));
            return out;
        }
        List<String> rows = def.board().toAscii();
        for (int y = 0; y < rows.size(); y++) out.add(String.format("%2d ", y) + rows.get(y));
        return out;
    }

    private static int[] parse(String s) {
        String[] p = s.split(",");
        try { return new int[]{Integer.parseInt(p[0].trim()), Integer.parseInt(p[1].trim())}; } catch (RuntimeException e) { return null; }
    }
}
