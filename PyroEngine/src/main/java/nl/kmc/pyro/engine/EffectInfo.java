package nl.kmc.pyro.engine;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Everything there is to know about an effect: what the real one is, how it is made here, what can be set and how good it is. */
public final class EffectInfo {

    public enum Group {
        BOUQUET("Klassieke boeketten"), HANGING("Hangend en vallend"), MOTION("Beweging en splitsing"), DETAIL("Flits, glitter en flikkering"),
        SHAPE("Vormen"), GROUND("Opstijgend en grond"), SOUND("Geluid"), PATTERN("Afvuurpatronen en combinaties");
        public final String title;
        Group(String title) { this.title = title; }
    }

    /** How close it comes to the real thing, as far as can be said without an expert looking at it. */
    public enum Likeness { RECOGNISABLE("vorm en beweging herkenbaar"), INTERPRETATION("Minecraft-interpretatie");
        public final String title;
        Likeness(String title) { this.title = title; }
    }

    public final String id, name;
    public final Group group;
    public String real = "", how = "", limits = "", particles = "TRAIL (gloeiende RGB-stippen)", sounds = "lift en knal";
    public Likeness likeness = Likeness.RECOGNISABLE;
    private final Map<String, ParamSpec> params = new LinkedHashMap<>();

    public EffectInfo(String id, String name, Group group) { this.id = id; this.name = name; this.group = group; }

    public EffectInfo real(String s) { real = s; return this; }
    public EffectInfo how(String s) { how = s; return this; }
    public EffectInfo limits(String s) { limits = s; return this; }
    public EffectInfo particles(String s) { particles = s; return this; }
    public EffectInfo sounds(String s) { sounds = s; return this; }
    public EffectInfo interpretation() { likeness = Likeness.INTERPRETATION; return this; }
    public EffectInfo with(ParamSpec... specs) { for (ParamSpec p : specs) params.put(p.name(), p); return this; }

    /** Another default for a parameter that is already there: {@code def("stars", 40, "life", 80)}. */
    public EffectInfo def(Object... pairs) {
        for (int i = 0; i < pairs.length; i += 2) {
            ParamSpec p = params.get((String) pairs[i]);
            if (p == null) throw new IllegalStateException(id + " has no parameter " + pairs[i]);
            params.put(p.name(), p.withDefault(pairs[i + 1]));
        }
        return this;
    }

    public Map<String, ParamSpec> params() { return java.util.Collections.unmodifiableMap(params); }

    /** For an effect that fires another one ("effect" parameter): the settings of that other effect are allowed too. */
    private ParamSpec spec(String key, Map<String, ?> given, EffectLibrary lib) {
        ParamSpec own = params.get(key);
        ParamSpec what = params.get("effect");
        if (own != null || what == null || lib == null || key.equals("effect")) return own;
        Effect e = lib.get(String.valueOf(given.containsKey("effect") ? given.get("effect") : what.def()));
        return e == null || e.info() == this ? null : e.info().params.get(key);
    }

    /** Puts {@code given} over the defaults. What is wrong is reported and replaced by the default. */
    public Params read(Map<String, ?> given, EffectLibrary lib, List<String> problems) {
        Map<String, Object> m = new LinkedHashMap<>();
        java.util.Set<String> ok = new java.util.HashSet<>();
        for (ParamSpec p : params.values()) m.put(p.name(), p.def());
        for (var e : given.entrySet()) {
            ParamSpec p = spec(e.getKey(), given, lib);
            if (p == null) { problems.add("parameter '" + e.getKey() + "' hoort niet bij " + id + " (wel: " + String.join(", ", params.keySet()) + ")"); continue; }
            try { m.put(p.name(), p.read(e.getValue(), lib)); ok.add(p.name()); }
            catch (IllegalArgumentException ex) { problems.add(ex.getMessage()); }
        }
        return new Params(m, ok);
    }

    public Params defaults() { return read(Map.of(), null, new ArrayList<>()); }
}
