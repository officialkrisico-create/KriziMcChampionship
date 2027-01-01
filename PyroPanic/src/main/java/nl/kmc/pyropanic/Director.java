package nl.kmc.pyropanic;

import java.util.*;

/** Chooses the waves of a round: random, but never unfair, never the same twice in a row and always harder than before. */
public final class Director {

    public enum Type { SINGLE, DOUBLE, CROSSFIRE, DELAYED, FAKE, CHAIN, BARRAGE, RUN, MIDNIGHT }
    public enum Special { SPEED, MEMORY, GOLD, WIND, DARK, MIDNIGHT }

    /** A wave as it is written in the config. */
    public record Template(String name, Type type, List<Pattern> patterns, int from, int to, int weight, int hits, int gap, boolean rare) { }

    public record Settings(double warning, double perRound, int minWarning, int rest, List<Integer> extraWaveAt, double warningFactor, double density,
                           Fairness.Rules fairness, int specialEvery, List<Special> specials, Map<Integer, Special> fixed) { }

    /** One wave as it will be fired. */
    public record Wave(String name, Type type, List<Impact> impacts) {
        public int length() { return impacts.stream().mapToInt(Impact::hit).max().orElse(0); }
    }

    public record Round(int number, int half, Special special, List<Wave> waves) { }

    private static final int RARE_ROUNDS = 5, GUST = 22, STROKES = 12;

    private final Settings set;
    private final List<Template> templates;
    private final Random rnd;
    private String last = "";
    private Pattern lastPattern;
    private int lastRare = -RARE_ROUNDS;
    private int specials;
    private List<boolean[]> stamps = List.of(Pattern.K);

    /** The logos a rocket can have, as the cells that hit. */
    void stamps(List<boolean[]> l) { if (!l.isEmpty()) stamps = List.copyOf(l); }

    private Pattern.Shape shape(Pattern p, int half, int side, double density) {
        if (p != Pattern.LOGO) return p.make(half, side, density, rnd);
        int k = rnd.nextInt(stamps.size());
        Pattern.Shape s = p.make(half, side, density, rnd, stamps.get(k));
        s.stamp = k;
        return s;
    }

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
        if (set.fixed.containsKey(round)) special = set.fixed.get(round);
        if (special == Special.MIDNIGHT) {
            Wave w = midnight(half, players, Math.max(set.minWarning, (int) (warning(round, null) * 0.8)));
            if (w != null) { last = w.name; return new Round(round, half, special, List.of(w)); }
            special = null;
        }
        int n = 1;
        for (int at : set.extraWaveAt) if (round >= at) n++;
        List<Wave> waves = new ArrayList<>();
        for (int i = 0; i < n; i++) waves.add(wave(round, half, players, special));
        return new Round(round, half, special, waves);
    }

    private Wave wave(int round, int half, int players, Special special) {
        List<Template> can = new ArrayList<>();
        for (Template t : templates) if (round >= t.from && round <= t.to && !(t.rare && round - lastRare < RARE_ROUNDS)) can.add(t);
        if (special == Special.WIND) { List<Template> calm = can.stream().filter(t -> t.type == Type.SINGLE || t.type == Type.DOUBLE).toList(); if (!calm.isEmpty()) can = new ArrayList<>(calm); }
        if (can.isEmpty()) can.addAll(templates);
        if (can.size() > 1) can.removeIf(t -> t.name.equals(last));
        while (!can.isEmpty()) {
            Template t = draw(can);
            Wave w = make(t, half, players, warning(round, special), special == Special.WIND);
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
    public Wave make(Template t, int half, int players, int warning) { return make(t, half, players, warning, false); }

    private Wave make(Template t, int half, int players, int warning, boolean wind) {
        for (int i = 0; i < 60; i++) {
            double density = set.density * (1 - 0.006 * i);
            List<Impact> w = build(t, half, warning, density, i < 20);
            if (wind) w = blown(w, half);
            if (Fairness.fair(w, half, players, set.fairness) && Fairness.danger(w, half) >= set.fairness.minDanger()) return new Wave(t.name, t.type, w);
        }
        return null;
    }

    /** Everything lands somewhere else than it was shown: the wind takes it along halfway, and then you get your full time again. */
    private List<Impact> blown(List<Impact> w, int half) {
        int far = Math.max(1, Math.min(4, half / 3)), dx = 0, dz = 0;
        while (Math.abs(dx) + Math.abs(dz) < far) { dx = rnd.nextInt(2 * far + 1) - far; dz = rnd.nextInt(2 * far + 1) - far; }
        List<Impact> out = new ArrayList<>();
        for (Impact i : w) { if (i.part()) return w; i.shape().blow(dx, dz, GUST); out.add(new Impact(i.show(), i.hit() + GUST, i.pattern(), i.shape(), i.fake())); }
        return out;
    }

    /** Twelve strokes, twelve impacts. Built from the last to the first, so there is always a way through all of them. Null when it does not work out. */
    Wave midnight(int half, int players, int each) {
        List<Pattern> from = List.of(Pattern.RING, Pattern.CURTAIN, Pattern.MINE, Pattern.CROSSETTE, Pattern.RAIN, Pattern.FAN);
        for (int again = 0; again < 5; again++) {
            LinkedList<Impact> l = new LinkedList<>();
            Pattern before = null;
            for (int k = STROKES - 1; k >= 0; k--) {
                Impact fits = null;
                for (int i = 0; i < 40 && fits == null; i++) {
                    Pattern p = pick(from, before);
                    l.addFirst(new Impact(k * each, (k + 1) * each, p, p.make(half, rnd.nextInt(4), set.density * (0.9 - 0.008 * i), rnd), false));
                    int start = k * each;
                    List<Impact> rest = l.stream().map(m -> new Impact(m.show() - start, m.hit() - start, m.pattern(), m.shape(), false)).toList();
                    if (Fairness.fair(rest, half, players, set.fairness) && Fairness.danger(rest.subList(0, 1), half) >= set.fairness.minDanger()) fits = l.getFirst(); else l.removeFirst();
                }
                if (fits == null) break;
                before = fits.pattern();
            }
            if (l.size() == STROKES) return new Wave("midnight", Type.MIDNIGHT, List.copyOf(l));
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
            case SINGLE, MIDNIGHT -> out.add(new Impact(0, warning, a, shape(a, half, side, density), false));
            case RUN -> {
                Pattern.Shape whole = shape(a, half, side, density);
                if (!a.runs()) { out.add(new Impact(0, warning, a, whole, false)); break; }
                int n = half < 4 ? 4 : 8, k = 0, gap = Math.max(2, t.gap / n / 2 * 2);
                for (Pattern.Shape s : whole.parts(n)) { if (!s.tiles.isEmpty()) out.add(new Impact(0, warning + k * gap, a, s, false)); k++; }
            }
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
