package nl.kmc.pyro.engine;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** The one place where every effect is registered; shows, tests and Pyro Panic all take them from here. */
public final class EffectLibrary {

    private final Map<String, Effect> effects = new LinkedHashMap<>();

    /** Adds an effect. Its id must be new and its defaults must be valid, so a mistake shows at once. */
    public void register(Effect e) {
        EffectInfo i = e.info();
        if (!i.id.matches("[a-z0-9-]+")) throw new IllegalArgumentException("invalid effect id '" + i.id + "'");
        if (effects.containsKey(i.id)) throw new IllegalArgumentException("effect '" + i.id + "' exists already");
        for (ParamSpec p : i.params().values())
            if (p.type() == ParamSpec.Type.NUMBER || p.type() == ParamSpec.Type.COLORS) p.read(p.def(), this);
        effects.put(i.id, e);
    }

    public void unregister(String id) { effects.remove(id); }

    public Effect get(String id) { return id == null ? null : effects.get(id.toLowerCase(Locale.ROOT)); }
    public Collection<Effect> all() { return java.util.Collections.unmodifiableCollection(effects.values()); }
    public List<Effect> in(EffectInfo.Group g) { return effects.values().stream().filter(e -> e.info().group == g).toList(); }
}
