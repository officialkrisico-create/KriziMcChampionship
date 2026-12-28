package nl.kmc.pyropanic;

import nl.kmc.pyro.effects.Make;
import nl.kmc.pyro.engine.*;
import nl.kmc.pyro.plugin.PyroEngine;
import org.bukkit.Location;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The fireworks of Pyro Panic, all from the library of PyroEngine. This only draws what the game has already decided;
 * the game never asks it anything. Only made when PyroEngine is on the server.
 */
final class Visuals {

    private static final String SHELL = "panic-shell";
    private final List<PyroEngine.Run> runs = new ArrayList<>();

    /** A shell that flies to a point in a fixed number of ticks and opens there as any effect that can open in the air. */
    private static Effect shell() {
        EffectInfo i = new EffectInfo(SHELL, "Pyro Panic shell", EffectInfo.Group.PATTERN)
                .real("Een bom die op een dak wordt geschoten.").how("Vliegt in een boog in een vast aantal ticks naar een punt en opent daar als het gekozen effect.")
                .with(ParamSpec.text("effect", ParamSpec.Type.EFFECT, "peony", "waarin hij openbarst"), ParamSpec.text("colors", ParamSpec.Type.COLORS, "white", "kleur"),
                        ParamSpec.num("dx", 0, -200, 200, "doel"), ParamSpec.num("dy", 0, -200, 200, "doel"), ParamSpec.num("dz", 0, -200, 200, "doel"), ParamSpec.num("ticks", 30, 2, 400, "vliegtijd"), ParamSpec.num("volume", 1, 0, 2, "geluid"));
        return Make.combo(i, l -> {
            int t = l.params.whole("ticks");
            Star s = new Star();
            s.x = l.x; s.y = l.y; s.z = l.z;
            s.drag = 1;
            s.gravity = 0.03;
            s.life = t;
            s.vx = l.params.num("dx") / t; s.vz = l.params.num("dz") / t;
            s.vy = l.params.num("dy") / t + s.gravity * (t + 1) / 2;
            s.color = l.params.colors().pick(0);
            s.mass = 4; s.thickness = 0.2;
            s.fadeFrom = 1;
            s.tail = new Star.Tail(0.3, 14, 0.3, 0.08, null);
            Effect what = l.other("effect");
            s.onEnd = e -> l.openAt(what, e.x, e.y, e.z);
            l.sound(Canvas.Cue.LIFT, 1, 1);
            l.sound(Canvas.Cue.WHISTLE, 0.5, 1.4);
            l.sky.add(s);
        });
    }

    private PyroEngine engine() {
        PyroEngine e = PyroEngine.get();
        if (e != null && e.library().get(SHELL) == null) e.library().register(shell());
        return e;
    }

    void fire(String effect, Map<String, ?> settings, Location from, double lean) {
        PyroEngine e = engine();
        if (e == null) return;
        runs.removeIf(r -> r.show.done());
        PyroEngine.Run r = e.fire(effect, settings, from, lean);
        if (r != null) runs.add(r);
    }

    /** The shell of an attack: from the launcher to the middle of its pattern, open just before the impact. */
    void attack(Impact i, PanicConfig.Look look, Location launcher, Location middle, int ticks) {
        Map<String, Object> m = new LinkedHashMap<>();
        double height = i.pattern() == Pattern.MINE || i.pattern() == Pattern.FAN ? 3 : 9;
        m.put("effect", look.effect());
        m.put("colors", look.color());
        m.put("dx", middle.getX() - launcher.getX());
        m.put("dy", middle.getY() + height - launcher.getY());
        m.put("dz", middle.getZ() - launcher.getZ());
        m.put("ticks", Math.max(4, ticks - 6));
        PyroEngine e = engine();
        Effect what = e == null ? null : e.library().get(look.effect());
        if (!(what instanceof Effect.Shell)) return;
        if (what.info().params().containsKey("size")) m.put("size", Math.max(2, Math.min(14, i.shape().size)));
        if (what.info().params().containsKey("life")) m.put("life", 22);
        if (what.info().params().containsKey("tilt")) m.put("tilt", 0);        // the ring lies flat above its own tiles
        fire(SHELL, m, launcher, 0);
        if (i.pattern() == Pattern.FAN) fire("fan", Map.of("colors", look.color(), "height", 10, "shots", 5), launcher, 0);
    }

    /** On the moment of impact. */
    void hit(Impact i, PanicConfig.Look look, Location middle) {
        if (i.pattern() == Pattern.MINE) fire("mine", Map.of("colors", look.color() + ",white", "size", 9, "spread", 40, "stars", 40), middle, 0);
        if (i.pattern() == Pattern.CURTAIN) fire("aquacarpet", Map.of("colors", look.color(), "shots", 3, "stars", 16, "gap", 0, "size", 4), middle, 0);
    }

    void stop() {
        PyroEngine e = PyroEngine.get();
        if (e != null) runs.forEach(e::stop);
        runs.clear();
    }
}
