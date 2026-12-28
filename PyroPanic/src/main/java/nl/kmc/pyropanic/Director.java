package nl.kmc.pyropanic;

import java.util.*;

/** Chooses the waves of a round: random, but never unfair, never the same twice in a row and always harder than before. */
public final class Director {

    public enum Type { SINGLE, DOUBLE, CROSSFIRE, DELAYED, FAKE, CHAIN, BARRAGE }
    public enum Special { SPEED, MEMORY, GOLD }

    /** A wave as it is written in the config. */
    public record Template(String name, Type type, List<Pattern> patterns, int from, int to, int weight, int hits, int gap, boolean rare) { }

    public record Settings(double warning, double perRound, int minWarning, int rest, List<Integer> extraWaveAt, double warningFactor, double density,
                           Fairness.Rules fairness, int specialEvery, List<Special> specials) { }

    /** One wave as it will be fired. */
    public record Wave(String name, Type type, List<Impact> impacts) {
        public int length() { return impacts.stream().mapToInt(Impact::hit).max().orElse(0); }
    }

    public record Round(int number, int half, Special special, List<Wave> waves) { }

    private static final int RARE_ROUNDS = 5;

    private final Settings set;
    private final List<Template> templates;
    private final Random rnd;
    private String last = "";
    private Pattern lastPattern;
    private int lastRare = -RARE_ROUNDS;
    private int specials;

    public Director(Settings set, List<Template> templates, long seed) {
        if (templates.isEmpty()) throw new IllegalArgumentException("no waves");
        this.set = set;
        this.templates = List.copyOf(templates);
        this.rnd = new Random(seed);
    }

    /** Ticks between seeing and hitting in this round. */
    public int warning(int round, Special special) {
        double w = set.warning * set.warningFactor * Math.pow(set.perRound, round - 1) * (special == Special.SPEED ? 0.8 : 1);
        return Math.max(set.minWarning, (int) Math.round(w));
    }

    public Round plan(int round, int half, int players) {
        Special special = null;
        if (set.specialEvery > 0 && round % set.specialEvery == 0 && !set.specials.isEmpty()) special = set.specials.get(specials++ % set.specials.size());
        int n = 1;
        for (int at : set.extraWaveAt) if (round >= at) n++;
        List<Wave> waves = new ArrayList<>();
        for (int i = 0; i < n; i++) waves.add(wave(round, half, players, special));
        return new Round(round, half, special, waves);
    }

    private Wave wave(int round, int half, int players, Special special) {
        List<Template> can = new ArrayList<>();
        for (Template t : templates) if (round >= t.from && round <= t.to && !(t.rare && round - lastRare < RARE_ROUNDS)) can.add(t);
        if (can.isEmpty()) can.addAll(templates);
        if (can.size() > 1) can.removeIf(t -> t.name.equals(last));
        while (!can.isEmpty()) {
            Template t = draw(can);
            Wave w = make(t, half, players, warning(round, special));
            if (w != null) {
                last = t.name;
                if (t.rare) lastRare = round;
                lastPattern = w.impacts.get(0).pattern();
                return w;
            }
            can.remove(t);                                     // does not fit on this roof
        }
        return fallback(half, warning(round, special));
    }

    private Template draw(List<Template> can) {
        int total = can.stream().mapToInt(t -> Math.max(1, t.weight)).sum(), r = rnd.nextInt(total);
        for (Template t : can) if ((r -= Math.max(1, t.weight)) < 0) return t;
        return can.get(0);
    }

    /** Tries this wave until it is fair and not boring; gets a little easier with every try. Null when it does not work out. */
    public Wave make(Template t, int half, int players, int warning) {
        for (int i = 0; i < 60; i++) {
            double density = set.density * (1 - 0.006 * i);
            List<Impact> w = build(t, half, warning, density, i < 20);
            if (Fairness.fair(w, half, players, set.fairness) && Fairness.danger(w, half) >= set.fairness.minDanger()) return new Wave(t.name, t.type, w);
        }
        return null;
    }

    private Pattern pick(List<Pattern> from, Pattern not) {
        List<Pattern> l = new ArrayList<>(from);
        if (l.size() > 1) l.remove(not);
        return l.get(rnd.nextInt(l.size()));
    }

    private List<Impact> build(Template t, int half, int warning, double density, boolean fresh) {
        Pattern a = pick(t.patterns, fresh ? lastPattern : null), b = pick(t.patterns, a);
        int side = rnd.nextInt(4), across = (side + 1 + rnd.nextInt(3)) % 4;
        double shared = density * 0.75;                          // two at once: each a little thinner
        List<Impact> out = new ArrayList<>();
        switch (t.type) {
            case SINGLE -> out.add(new Impact(0, warning, a, a.make(half, side, density, rnd), false));
            case DOUBLE -> { out.add(new Impact(0, warning, a, a.make(half, side, shared, rnd), false)); out.add(new Impact(0, warning, b, b.make(half, across, shared, rnd), false)); }
            case CROSSFIRE -> { out.add(new Impact(0, warning, Pattern.FAN, Pattern.FAN.make(half, side, shared, rnd), false)); out.add(new Impact(0, warning, Pattern.FAN, Pattern.FAN.make(half, (side + 1) % 4, shared, rnd), false)); }
            case DELAYED -> { out.add(new Impact(0, warning, a, a.make(half, side, density, rnd), false)); out.add(new Impact(0, warning + t.gap, b, b.make(half, across, density, rnd), false)); }
            case FAKE -> { boolean first = rnd.nextBoolean(); out.add(new Impact(0, warning, a, a.make(half, side, shared, rnd), first)); out.add(new Impact(0, warning, b, b.make(half, across, shared, rnd), !first)); }
            case CHAIN, BARRAGE -> {
                int each = t.type == Type.BARRAGE ? Math.max(set.minWarning, (int) (warning * 0.8)) : warning, at = 0;
                Pattern p = a;
                for (int i = 0; i < Math.max(2, t.hits); i++) {
                    out.add(new Impact(at, at + each, p, p.make(half, (side + i) % 4, density, rnd), false));
                    at += each;
                    p = pick(t.patterns, p);
                }
            }
        }
        return out;
    }

    /** One half of the roof is hit: always possible; the warning is as long as it takes to walk out of it. */
    private Wave fallback(int half, int warning) {
        Pattern.Shape s = new Pattern.Shape(half, rnd.nextInt(4));
        for (int x = -half; x < 0; x++) for (int z = -half; z <= half; z++) s.tile(x, z);
        s.size = half;
        int needed = (int) Math.ceil((half + 1.5) / set.fairness.perTick()) + set.fairness.reaction();
        return new Wave("half", Type.SINGLE, List.of(new Impact(0, Math.max(warning, needed), Pattern.CURTAIN, s, false)));
    }
}
