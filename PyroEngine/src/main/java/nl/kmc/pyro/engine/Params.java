package nl.kmc.pyro.engine;

import java.util.LinkedHashMap;
import java.util.Map;

/** The settings one firing uses: the defaults of the effect with your own on top. */
public final class Params {

    private final Map<String, Object> values;
    private final java.util.Set<String> given;
    private Palette palette;

    Params(Map<String, Object> values, java.util.Set<String> given) { this.values = values; this.given = given; }

    /** Set by somebody, so not the default of the effect. */
    public boolean isGiven(String name) { return given.contains(name); }

    public double num(String name) {
        Object v = values.get(name);
        if (!(v instanceof Number n)) throw new IllegalArgumentException("parameter '" + name + "' hoort niet bij dit effect");
        return n.doubleValue();
    }

    public double num(String name, double otherwise) { return values.get(name) instanceof Number n ? n.doubleValue() : otherwise; }
    public int whole(String name) { return (int) Math.round(num(name)); }
    public String text(String name) { Object v = values.get(name); return v == null ? "" : String.valueOf(v); }
    public Map<String, Object> all() { return java.util.Collections.unmodifiableMap(values); }

    public Palette colors() {
        if (palette == null) palette = Palette.parse(values.containsKey("colors") ? text("colors") : "white");
        return palette;
    }

    /** The same settings with one changed. */
    public Params with(String name, Object value) {
        Map<String, Object> m = new LinkedHashMap<>(values);
        m.put(name, value);
        java.util.Set<String> g = new java.util.HashSet<>(given);
        g.add(name);
        return new Params(m, g);
    }
}
