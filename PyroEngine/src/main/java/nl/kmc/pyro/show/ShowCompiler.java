package nl.kmc.pyro.show;

import nl.kmc.pyro.engine.*;

import java.util.*;
import java.util.function.Predicate;

/**
 * Turns the text of a show into shots. A line with a mistake is left out and reported; the rest of the show still
 * works. {@code errors} are lines that do not play, {@code warnings} are things that play but are probably not meant.
 */
public final class ShowCompiler {

    public record Result(List<Shot> shots, List<String> errors, List<String> warnings, int length, String music, int musicAt) {
        public boolean ok() { return errors.isEmpty(); }
    }

    private static final Set<String> OWN = Set.of("at", "effect", "launcher", "launchers", "lean", "part", "choreo", "repeat", "every", "mirror", "note", "shots", "gap", "angle", "height", "colors");
    private static final int MAX_SHOTS = 5000;

    private final EffectLibrary lib;
    private final Predicate<String> soundExists;
    private Show show;
    private Map<String, Show.Launcher> launchers;
    private List<Shot> shots;
    private List<String> errors, warnings;

    public ShowCompiler(EffectLibrary lib, Predicate<String> soundExists) { this.lib = lib; this.soundExists = soundExists; }

    public Result compile(Show s, List<String> readProblems) {
        show = s;
        shots = new ArrayList<>();
        errors = new ArrayList<>(readProblems);
        warnings = new ArrayList<>();
        launchers = new LinkedHashMap<>();
        s.launchers.forEach((name, m) -> {
            try {
                launchers.put(name, new Show.Launcher(name, num(m, "x", 0, -300, 300), num(m, "y", 0, -200, 300), num(m, "z", 0, -300, 300), num(m, "lean", 0, -80, 80), num(m, "forward", 0, -80, 80)));
                for (String k : m.keySet()) if (!Set.of("x", "y", "z", "lean", "forward").contains(k)) warnings.add("launcher '" + name + "': '" + k + "' ken ik niet");
            } catch (IllegalArgumentException e) { errors.add("launcher '" + name + "': " + e.getMessage()); }
        });
        if (launchers.isEmpty()) errors.add("de show heeft geen launchers");
        for (int i = 0; i < s.timeline.size(); i++) line(s.timeline.get(i), "timeline regel " + (i + 1), 0, false, new ArrayDeque<>());
        for (String part : s.parts.keySet()) if (s.timeline.stream().noneMatch(l -> part.equals(String.valueOf(l.get("part")))) && s.parts.values().stream().noneMatch(p -> p.stream().anyMatch(l -> part.equals(String.valueOf(l.get("part"))))))
            warnings.add("deel '" + part + "' wordt nergens gebruikt");
        shots.sort(Comparator.comparingInt(Shot::tick));
        conflicts();
        int musicAt = 0;
        String music = s.music.isBlank() ? "" : s.music.contains(":") ? s.music : "kmc:music." + s.music.toLowerCase(Locale.ROOT);
        if (!music.isEmpty()) {
            try { musicAt = s.ticks(s.musicAt, false); } catch (IllegalArgumentException e) { errors.add("music-at: " + e.getMessage()); }
            if (!soundExists.test(music)) { errors.add("muziek '" + s.music + "' bestaat niet in de resourcepack of in Minecraft; de show speelt zonder muziek"); music = ""; }
        }
        int length = shots.isEmpty() ? 0 : shots.get(shots.size() - 1).tick();
        return new Result(List.copyOf(shots), List.copyOf(errors), List.copyOf(warnings), length, music, musicAt);
    }

    private static double num(Map<String, Object> m, String key, double def, double min, double max) {
        Object o = m.get(key);
        if (o == null) return def;
        double d;
        try { d = Double.parseDouble(String.valueOf(o)); } catch (NumberFormatException e) { throw new IllegalArgumentException(key + ": '" + o + "' is geen getal"); }
        if (!(d >= min && d <= max)) throw new IllegalArgumentException(key + ": " + o + " valt buiten " + ParamSpec.fmt(min) + " tot " + ParamSpec.fmt(max));
        return d;
    }

    private void line(Map<String, Object> l, String where, int from, boolean mirrored, Deque<String> inside) {
        try {
            long kinds = java.util.stream.Stream.of("effect", "part", "choreo").filter(l::containsKey).count();
            if (kinds == 0) throw new IllegalArgumentException("geen effect, part of choreo");
            if (l.containsKey("part") && kinds > 1) throw new IllegalArgumentException("part kan niet samen met effect of choreo");
            if (!l.containsKey("at")) throw new IllegalArgumentException("'at' ontbreekt");
            int at = from + show.ticks(l.get("at"), inside.isEmpty());
            int repeat = (int) num(l, "repeat", 1, 1, 500), every = l.containsKey("every") ? show.ticks(l.get("every"), false) : 20;
            boolean mirror = mirrored ^ Boolean.parseBoolean(String.valueOf(l.getOrDefault("mirror", false)));
            for (int r = 0; r < repeat; r++) {
                int t = at + r * every;
                if (l.containsKey("part")) part(l, where, t, mirror, inside);
                else if (l.containsKey("choreo")) choreo(l, where, t, mirror);
                else effect(l, where, t, mirror);
            }
        } catch (IllegalArgumentException e) { errors.add(where + ": " + e.getMessage()); }
    }

    private void part(Map<String, Object> l, String where, int at, boolean mirror, Deque<String> inside) {
        String name = String.valueOf(l.get("part"));
        List<Map<String, Object>> lines = show.parts.get(name);
        if (lines == null) throw new IllegalArgumentException("deel '" + name + "' bestaat niet");
        if (inside.contains(name)) throw new IllegalArgumentException("deel '" + name + "' gebruikt zichzelf");
        inside.push(name);
        for (int i = 0; i < lines.size(); i++) {
            String w = "deel '" + name + "' regel " + (i + 1);
            int before = errors.size();
            line(lines.get(i), w, at, mirror, inside);
            for (int k = errors.size() - 1; k >= before; k--) if (errors.indexOf(errors.get(k)) < k) errors.remove(k);      // a part that is used five times has one mistake, not five
        }
        inside.pop();
    }

    private List<Show.Launcher> launchersOf(Map<String, Object> l) {
        Object o = l.containsKey("launchers") ? l.get("launchers") : l.get("launcher");
        if (o == null || "all".equals(o)) return launchers.values().stream().sorted(Comparator.comparingDouble(Show.Launcher::x)).toList();
        List<Show.Launcher> out = new ArrayList<>();
        for (Object n : o instanceof Collection<?> c ? c : List.of(String.valueOf(o).split("\\s*,\\s*"))) {
            Show.Launcher one = launchers.get(String.valueOf(n));
            if (one == null) throw new IllegalArgumentException("launcher '" + n + "' bestaat niet (wel: " + String.join(", ", launchers.keySet()) + ")");
            out.add(one);
        }
        return out;
    }

    /** The launcher on the other side; when there is none the shot comes from the same launcher. */
    private Show.Launcher opposite(Show.Launcher l) {
        return launchers.values().stream().filter(o -> Math.abs(o.x() + l.x()) < 0.5 && Math.abs(o.z() - l.z()) < 0.5).findFirst().orElse(l);
    }

    private void add(int tick, Show.Launcher l, Effect e, Map<String, Object> params, double lean, boolean mirror, String where) {
        List<String> wrong = new ArrayList<>();
        Params p = e.info().read(params, lib, wrong);
        if (!wrong.isEmpty()) throw new IllegalArgumentException(String.join("; ", wrong));
        if (shots.size() >= MAX_SHOTS) throw new IllegalArgumentException("meer dan " + MAX_SHOTS + " schoten; de rest vervalt");
        shots.add(new Shot(tick, mirror ? opposite(l) : l, e, p, mirror ? -lean : lean, where));
    }

    private Effect known(String id) {
        Effect e = lib.get(id);
        if (e == null) throw new IllegalArgumentException("effect '" + id + "' bestaat niet");
        return e;
    }

    private void effect(Map<String, Object> l, String where, int at, boolean mirror) {
        Effect e = known(String.valueOf(l.get("effect")));
        Map<String, Object> params = new LinkedHashMap<>();
        l.forEach((k, v) -> { if (!Set.of("at", "effect", "launcher", "launchers", "lean", "repeat", "every", "mirror", "note", "of").contains(k)) params.put(k, v); });
        if (l.containsKey("of")) params.put("effect", l.get("of"));                    // "effect: fan, of: peony"
        double lean = num(l, "lean", 0, -80, 80);
        for (Show.Launcher from : launchersOf(l)) add(at, from, e, params, lean, mirror, where);
    }

    private void choreo(Map<String, Object> l, String where, int at, boolean mirror) {
        Choreography.Kind k = Choreography.all().get(String.valueOf(l.get("choreo")));
        if (k == null) throw new IllegalArgumentException("choreo '" + l.get("choreo") + "' bestaat niet (wel: " + String.join(", ", Choreography.all().keySet()) + ")");
        List<Show.Launcher> on = launchersOf(l);
        if (on.size() < k.minLaunchers()) throw new IllegalArgumentException(k.id() + " heeft minstens " + k.minLaunchers() + " launchers nodig");
        if (l.containsKey("effect") && !k.choosable()) throw new IllegalArgumentException(k.id() + " heeft een vast effect (" + k.effect() + ")");
        String effect = String.valueOf(l.getOrDefault("effect", k.effect()));
        known(effect);
        String colors = String.valueOf(l.getOrDefault("colors", k.colors()));
        try { Palette.parse(colors); } catch (IllegalArgumentException e) { throw new IllegalArgumentException("colors: " + e.getMessage()); }
        List<Choreography.Step> steps = new ArrayList<>();
        k.maker().make(new Choreography.Ask(on.size(), (int) num(l, "shots", k.shots(), 1, 40), l.containsKey("gap") ? show.ticks(l.get("gap"), false) : k.gap(),
                num(l, "angle", k.angle(), 0, 80), effect, num(l, "height", k.height(), 3, 110), colors.split(",")), steps);
        for (Choreography.Step s : steps) {
            Effect e = known(s.effect());
            Map<String, Object> params = new LinkedHashMap<>();
            if (s.effect().equals(effect)) l.forEach((key, v) -> { if (!OWN.contains(key)) params.put(key, v); });
            s.params().forEach((key, v) -> { if (e.info().params().containsKey(key)) params.put(key, v); });        // a salute has no colour to set
            add(at + s.delay(), on.get(s.launcher()), e, params, s.lean(), mirror, where);
        }
    }

    private void conflicts() {
        Map<String, Shot> seen = new HashMap<>();
        Set<String> said = new HashSet<>();
        for (Shot s : shots) {
            String key = s.tick() + "/" + s.launcher().name() + "/" + s.effect().info().id + "/" + s.lean() + "/" + s.params().all();
            Shot other = seen.putIfAbsent(key, s);
            if (other != null && said.add(s.line() + other.line())) warnings.add(s.line() + ": precies hetzelfde schot als " + other.line() + " (launcher " + s.launcher().name() + ", tick " + s.tick() + ")");
        }
    }
}
