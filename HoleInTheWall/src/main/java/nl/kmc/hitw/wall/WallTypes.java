package nl.kmc.hitw.wall;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Set;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Registry of wall types (data, from config) and wall shapes (code that turns that data into
 * rectangles). Adding a variant is either a new config entry reusing an existing shape, or — for
 * something genuinely new — {@link #registerShape(String, WallShapeBuilder)} plus a config entry
 * that names it.
 */
public final class WallTypes {

    /** Narrowest gap ever generated, so event scaling can never make a hole impossible to enter. */
    public static final double MIN_GAP = 1.4;
    /** Minimum solid space kept between two gaps of one wall. */
    private static final double GAP_SEPARATION = 1.5;

    private final Map<String, WallTypeDef> defs = new LinkedHashMap<>();
    private final Map<String, WallShapeBuilder> builders = new LinkedHashMap<>();

    public WallTypes() {
        registerShape("HOLES", WallTypes::buildHoles);
        registerShape("BAR",   WallTypes::buildBar);
        registerShape("MOTIF", WallTypes::buildMotif);
        registerShape("SLIDER", WallTypes::buildSlider);
        registerShape("SHRINK", WallTypes::buildShrink);
        registerShape("SHUTTER", WallTypes::buildShutter);
        registerShape("STOPGO", WallTypes::buildStopGo);
        registerShape("CEILING", WallTypes::buildCeiling);
        registerShape("DOUBLE", WallTypes::buildDouble);
        registerShape("TUNNEL", WallTypes::buildTunnel);
        registerShape("FAKE", WallTypes::buildFake);
        registerShape("HOURGLASS", WallTypes::buildHourglass);
        registerShape("GATES", WallTypes::buildGates);
        registerShape("STENCIL", WallTypes::buildStencil);
        registerShape("HALF", WallTypes::buildHalf);
        registerShape("WINDOW", WallTypes::buildWindow);
        registerShape("GROWING", WallTypes::buildGrowing);
        registerShape("HIDDEN", WallTypes::buildHidden);
        registerShape("COMBO", this::buildCombo);
        registerShape("SPINNER", WallTypes::buildSpinner);
        registerShape("PLATE", WallTypes::buildPlate);
    }

    public void registerShape(String shape, WallShapeBuilder builder) { builders.put(shape.toUpperCase(Locale.ROOT), builder); }

    public void register(WallTypeDef def) { defs.put(def.id().toUpperCase(Locale.ROOT), def); }

    public void clear() { defs.clear(); }

    public WallTypeDef get(String id) { return id == null ? null : defs.get(id.toUpperCase(Locale.ROOT)); }

    public Collection<WallTypeDef> all() { return defs.values(); }

    public List<String> ids() { return new ArrayList<>(defs.keySet()); }

    /** Builds a wall of the given type. Throws if the type or its shape is unknown. */
    public WallShape build(String typeId, WallBuildContext ctx) {
        WallTypeDef def = get(typeId);
        if (def == null) throw new IllegalArgumentException("Unknown wall type: " + typeId);
        WallShapeBuilder builder = builders.get(def.shape().toUpperCase(Locale.ROOT));
        if (builder == null) throw new IllegalArgumentException("Wall type " + def.id() + " uses unknown shape " + def.shape());
        return builder.build(def, ctx);
    }

    // ── Built-in shapes ──────────────────────────────────────────────────────

    private static WallShape buildHoles(WallTypeDef def, WallBuildContext ctx) {
        final double H = heightOf(def, ctx);
        double gap = Math.max(MIN_GAP, def.gapWidth() * ctx.gapScale());
        List<Double> centers = GapPlacer.place(Math.max(1, def.holes()), gap, ctx, GAP_SEPARATION);

        List<Double> sorted = new ArrayList<>(centers);
        sorted.sort(Double::compare);

        List<Rect> solids = new ArrayList<>();
        double cursor = -ctx.halfWidth();
        for (double c : sorted) {
            double start = c - gap / 2, end = c + gap / 2;
            if (start - cursor > 0.01) solids.add(new Rect(cursor, start, 0, H));
            cursor = end;
        }
        if (ctx.halfWidth() - cursor > 0.01) solids.add(new Rect(cursor, ctx.halfWidth(), 0, H));

        if (def.flag("arch") && gap >= 2.8) {                 // a round arch above the head: the corners outside a half circle are filled in
            double r = gap / 2, spring = 2.0, step = 0.6;
            for (double c : sorted) {
                for (int j = 0; j * step < r; j++) {
                    double mid = (j + 0.5) * step;                           // height above the springing line
                    double inset = r - Math.sqrt(Math.max(0, r * r - mid * mid));
                    if (inset < 0.05) continue;
                    solids.add(new Rect(c - r, c - r + inset, spring + j * step, spring + (j + 1) * step));
                    solids.add(new Rect(c + r - inset, c + r, spring + j * step, spring + (j + 1) * step));
                }
                solids.add(new Rect(c - r, c + r, spring + Math.ceil(r / step) * step, H));      // above the round top: solid, the wall goes on
            }
            solids.sort(java.util.Comparator.comparingDouble(Rect::u0));
        }

        return new WallShape(def.id(), def.displayName(), materialOf(def, ctx), List.copyOf(solids),
                ctx.halfWidth(), def.thickness(), def.speedMult(), centers.get(0));
    }

    /** One of the type's {@code materials} (random per wall), else its {@code material}. */
    private static String materialOf(WallTypeDef def, WallBuildContext ctx) {
        List<String> mats = def.list("materials");
        List<String> seen = mats.stream().filter(m -> !BLACK.equals(m)).toList();
        if (!seen.isEmpty()) return seen.get(ctx.rnd().nextInt(seen.size()));
        return BLACK.equals(def.material()) ? "GRAY_CONCRETE" : def.material();
    }

    /** No wall is black: you hardly see it coming. An older config may still list it. */
    private static final String BLACK = "BLACK_CONCRETE";


    // ── Moving, deep and team walls ──────────────────────────────────────────

    /** Top of a tall low bar that needs the charged jump (about 2.5 blocks of jump with Jump Boost II clears it). */
    private static final double JUMP_TOP = 1.9;

    private static double smooth(double p) { return p * p * (3 - 2 * p); }

    /** A full wall from -half to +half, height h, with the given gaps cut out (gaps sorted by their start, not overlapping). */
    private static List<Rect> wallAround(double half, double h, List<double[]> gaps) {
        List<Rect> out = new ArrayList<>();
        double cursor = -half;
        for (double[] g : gaps) {
            out.add(new Rect(cursor, Math.max(cursor, g[0]), 0, h));
            cursor = g[1];
        }
        out.add(new Rect(cursor, Math.max(cursor, half), 0, h));
        return out;
    }

    private static double clampCenter(double c, double gap, WallBuildContext ctx) {
        double max = Math.max(0, ctx.maxAbsU() - gap / 2);
        return Math.max(-max, Math.min(max, c));
    }

    private static WallShape moving(WallTypeDef def, WallBuildContext ctx, WallMotion motion, double gapCenter) {
        return new WallShape(def.id(), def.displayName(), materialOf(def, ctx), List.copyOf(motion.solids(ctx.spawnS())),
                ctx.halfWidth(), def.thickness(), def.speedMult(), gapCenter, motion);
    }

    /** The gap slides sideways while the wall comes closer; it stops when the wall reaches the platform. */
    private static WallShape buildSlider(WallTypeDef def, WallBuildContext ctx) {
        final double H = heightOf(def, ctx);
        double gap = Math.max(MIN_GAP, def.gapWidth() * ctx.gapScale());
        boolean behindAnother = ctx.overlapWidth() > 0;
        // right behind another wall part (series combo) the gap starts exactly in line with that part's gap and never slides further than leaves
        // at least one block of both gaps open on top of each other: there is always a block-wide way straight through
        double c0 = behindAnother ? clampCenter(ctx.anchorU(), gap, ctx) : GapPlacer.place(1, gap, ctx, GAP_SEPARATION).get(0);
        double shift = Math.min(num(def, "shift", 7.0), Math.max(3.0, ctx.reach()));
        if (behindAnother) shift = Math.min(shift, Math.max(0.5, (gap + ctx.overlapWidth()) / 2 - 1.0));
        double c1 = clampCenter(c0 + (ctx.rnd().nextBoolean() ? shift : -shift), gap, ctx);
        if (!behindAnother && Math.abs(c1 - c0) < 2.5) c1 = clampCenter(c0 - Math.signum(c1 - c0 == 0 ? 1 : c1 - c0) * shift, gap, ctx);
        final double a = c0, b = c1, h = H;
        WallMotion m = s -> {
            double c = a + (b - a) * smooth(ctx.approach(s));
            return wallAround(ctx.halfWidth(), h, List.of(new double[]{c - gap / 2, c + gap / 2}));
        };
        return moving(def, ctx, m, c1);
    }

    /** The gap is wide at first and shrinks to its real size while the wall comes closer. */
    private static WallShape buildShrink(WallTypeDef def, WallBuildContext ctx) {
        final double H = heightOf(def, ctx);
        double gap = Math.max(MIN_GAP, def.gapWidth() * ctx.gapScale());
        double c = GapPlacer.place(1, gap * 2.2, ctx, GAP_SEPARATION).get(0);
        double start = Math.min(num(def, "start-scale", 2.4), Math.max(1.0, (ctx.maxAbsU() - Math.abs(c)) * 2 / gap));
        final double h = H;
        WallMotion m = s -> {
            double w = gap * (1 + (start - 1) * (1 - smooth(ctx.approach(s))));
            return wallAround(ctx.halfWidth(), h, List.of(new double[]{c - w / 2, c + w / 2}));
        };
        return moving(def, ctx, m, c);
    }

    /** The gap flaps: it is open for a part of a period (counted in blocks of the wall's travel) and closed for the rest. */
    private static WallShape buildShutter(WallTypeDef def, WallBuildContext ctx) {
        final double H = heightOf(def, ctx);
        double gap = Math.max(MIN_GAP, def.gapWidth() * ctx.gapScale());
        double c = GapPlacer.place(1, gap, ctx, GAP_SEPARATION).get(0);
        final double period = num(def, "period", 8.0), open = num(def, "open", 0.62), h = H, phase0 = ctx.rnd().nextDouble();
        WallMotion m = s -> {
            double ph = (((s / period) + phase0) % 1 + 1) % 1;
            double f = ph < open ? Math.min(1, Math.min(ph / 0.12, (open - ph) / 0.12)) : 0;
            double w = gap * f;
            return wallAround(ctx.halfWidth(), h, List.of(new double[]{c - w / 2, c + w / 2}));
        };
        return moving(def, ctx, m, c);
    }

    /** A normal gap, but the wall creeps up to the platform and then rushes over it. */
    private static WallShape buildStopGo(WallTypeDef def, WallBuildContext ctx) {
        WallShape base = buildHoles(def, ctx);
        final double r = ctx.platformRadius();
        final double creepFrom = r + num(def, "creep-from", 9.0), creepTo = r + num(def, "creep-to", 3.0);
        final double slow = num(def, "creep-speed", 0.22), rush = num(def, "rush-speed", 2.3);
        WallMotion m = new WallMotion() {
            @Override public List<Rect> solids(double s) { return base.solids(); }
            @Override public double speed(double s) { return s <= creepFrom && s > creepTo ? slow : s <= creepTo ? rush : 1.0; }
        };
        return new WallShape(base.typeId(), base.displayName(), base.material(), base.solids(), base.halfWidth(), base.thickness(),
                base.speedMult(), base.gapCenter(), m);
    }

    /** A bar that is high at first and comes down while the wall comes closer: sneak under it in the end. */
    private static WallShape buildCeiling(WallTypeDef def, WallBuildContext ctx) {
        final double from = num(def, "start-height", 4.5), to = def.yMin() > 0 ? def.yMin() : 1.6, top = def.yMax() > to ? def.yMax() : 5.0;
        WallMotion m = s -> List.of(new Rect(-ctx.halfWidth(), ctx.halfWidth(), from + (to - from) * smooth(ctx.approach(s)), top));
        return moving(def, ctx, m, Double.NaN);
    }

    /** Two walls close behind each other with their gaps at different places. */
    private static WallShape buildDouble(WallTypeDef def, WallBuildContext ctx) {
        final double H = heightOf(def, ctx);
        double gap = Math.max(MIN_GAP, def.gapWidth() * ctx.gapScale());
        double t = Math.max(2.5, def.thickness()), slice = Math.max(0.6, num(def, "slice", 0.8));
        double c0 = GapPlacer.place(1, gap, ctx, GAP_SEPARATION).get(0);
        double shift = Math.max(2.0, num(def, "shift", 3.2));
        double c1 = clampCenter(c0 + (ctx.rnd().nextBoolean() ? shift : -shift), gap, ctx);
        if (Math.abs(c1 - c0) < 1.5) c1 = clampCenter(c0 - shift, gap, ctx);
        List<Rect> solids = new ArrayList<>();
        for (Rect r : wallAround(ctx.halfWidth(), H, List.of(new double[]{c0 - gap / 2, c0 + gap / 2})))
            solids.add(r.depth(-t / 2, -t / 2 + slice));
        for (Rect r : wallAround(ctx.halfWidth(), H, List.of(new double[]{c1 - gap / 2, c1 + gap / 2})))
            solids.add(r.depth(t / 2 - slice, t / 2));
        return new WallShape(def.id(), def.displayName(), materialOf(def, ctx), List.copyOf(solids), ctx.halfWidth(), t, def.speedMult(), c1);
    }

    /**
     * A tunnel of {@code slices} blocks deep with a few small bends: the gap shifts sideways from slice to slice. With {@code lanes: 2} a second
     * tunnel runs beside it with the same bends, when the platform is wide enough for both.
     */
    private static WallShape buildTunnel(WallTypeDef def, WallBuildContext ctx) {
        final double H = heightOf(def, ctx);
        int n = (int) Math.max(3, Math.round(num(def, "slices", 5)));
        int bends = (int) Math.max(1, Math.min(n - 1, Math.round(num(def, "bends", 2))));
        double gap = Math.max(MIN_GAP, def.gapWidth() * ctx.gapScale());
        double shift = num(def, "bend-shift", 1.1);
        double sliceDepth = Math.max(0.2, num(def, "slice-depth", 1.0)), spacing = Math.max(0, num(def, "spacing", 0.0)), step = sliceDepth + spacing;
        double c = GapPlacer.place(1, gap, ctx, GAP_SEPARATION).get(0);
        double beside = 0;                                                    // where the second lane lies, seen from the first (0 = there is none)
        if (num(def, "lanes", 1) >= 2) {
            double d = gap + num(def, "lane-wall", 2.0), way = c > 0 ? -d : d;       // towards the middle first: there is the most room
            if (Math.abs(clampCenter(c + way, gap, ctx) - (c + way)) < 1e-6) beside = way;
        }
        Set<Integer> bendAt = new HashSet<>();
        while (bendAt.size() < bends) bendAt.add(1 + ctx.rnd().nextInt(n - 1));
        List<Rect> solids = new ArrayList<>();
        double last = c;
        for (int i = 0; i < n; i++) {
            if (bendAt.contains(i)) {
                double dir = ctx.rnd().nextBoolean() ? 1 : -1;
                double next = bend(c, dir * shift, beside, gap, ctx);
                if (Math.abs(next - c) < 0.3) next = bend(c, -dir * shift, beside, gap, ctx);
                c = next;
            }
            List<double[]> gaps = new ArrayList<>(List.of(new double[]{c - gap / 2, c + gap / 2}));
            if (beside != 0) gaps.add(beside > 0 ? 1 : 0, new double[]{c + beside - gap / 2, c + beside + gap / 2});
            for (Rect r : wallAround(ctx.halfWidth(), H, gaps))
                solids.add(r.depth(-n * step / 2.0 + i * step, -n * step / 2.0 + i * step + sliceDepth));
            last = c;
        }
        return new WallShape(def.id(), def.displayName(), materialOf(def, ctx), List.copyOf(solids), ctx.halfWidth(), n * step, def.speedMult(), last);
    }

    /** The new centre of the first lane after a bend; both lanes stay within reach. */
    private static double bend(double c, double by, double beside, double gap, WallBuildContext ctx) {
        double next = clampCenter(c + by, gap, ctx);
        return beside == 0 ? next : clampCenter(next + beside, gap, ctx) - beside;
    }

    /** A real gap and a fake one: the fake looks open but is shut with panes of glass. */
    private static WallShape buildFake(WallTypeDef def, WallBuildContext ctx) {
        final double H = heightOf(def, ctx);
        double gap = Math.max(MIN_GAP, def.gapWidth() * ctx.gapScale());
        List<Double> centers = GapPlacer.place(2, gap, ctx, GAP_SEPARATION + 1.0);
        double real = centers.get(0);
        double fake = centers.size() > 1 ? centers.get(1) : clampCenter(real + 2.5 * gap, gap, ctx);
        if (Math.abs(fake - real) < gap + 0.6) fake = clampCenter(real + (real > 0 ? -1 : 1) * 2.5 * gap, gap, ctx);
        List<double[]> gaps = new ArrayList<>(List.of(new double[]{real - gap / 2, real + gap / 2}, new double[]{fake - gap / 2, fake + gap / 2}));
        gaps.sort(Comparator.comparingDouble(g -> g[0]));
        List<Rect> solids = new ArrayList<>(wallAround(ctx.halfWidth(), H, gaps));
        String pane = def.options().get("fake-material") instanceof String s && !BLACK.equals(s) ? s : "LIGHT_BLUE_STAINED_GLASS";
        int panes = (int) Math.max(1, Math.round(H / gap));                   // about square, so the edges of the glass are not stretched
        for (int i = 0; i < panes; i++)
            solids.add(new Rect(fake - gap / 2, fake + gap / 2, H * i / panes, H * (i + 1) / panes).with(pane, null));
        solids.sort(Comparator.comparingDouble(Rect::u0));
        return new WallShape(def.id(), def.displayName(), materialOf(def, ctx), List.copyOf(solids), ctx.halfWidth(), def.thickness(),
                def.speedMult(), real);
    }

    /**
     * A big hourglass cut out of a light panel: sand lies in the upper bulb, runs through the neck and makes a heap on the floor.
     * You pass on the left or on the right of the heap; {@code waist} is the width of each of those two ways.
     */
    private static WallShape buildHourglass(WallTypeDef def, WallBuildContext ctx) {
        final double H = Math.max(9.0, heightOf(def, ctx));
        final String panel = "WHITE_CONCRETE", sand = "YELLOW_CONCRETE";
        double heap = num(def, "heap", 1.8), neck = 0.9, rim = 0.5;
        double way = Math.max(MIN_GAP, num(def, "waist", 1.7) * Math.max(1.0, ctx.gapScale() * 0.9));
        way = Math.max(MIN_GAP, Math.min(way, (2 * ctx.maxAbsU() - 2 * rim - heap) / 2));          // on a small platform it still fits
        double width = 2 * way + heap, box = width / 2 + rim, top = Math.min(H - 1.2, 11.0), mid = top / 2;
        double c = GapPlacer.place(1, 2 * box, ctx, GAP_SEPARATION).get(0);
        List<Rect> solids = new ArrayList<>(wallAround(ctx.halfWidth(), H, List.of(new double[]{c - box, c + box})));
        solids.add(new Rect(c - box, c + box, top + rim, H));
        solids.add(new Rect(c - box, c + box, top, top + rim).with(panel, null));
        int rows = 14;
        for (int i = 0; i < rows; i++) {
            double y0 = top * i / rows, y1 = top * (i + 1) / rows, y = (y0 + y1) / 2, open = bulb(Math.abs(y - mid) / mid, neck, width) / 2;
            solids.add(new Rect(c - box, c - open, y0, y1).with(panel, null));
            solids.add(new Rect(c + open, c + box, y0, y1).with(panel, null));
            if (y > mid && y < mid + top * 0.27) solids.add(new Rect(c - open, c + open, y0, y1).with(sand, null));      // what still has to run through
        }
        double high = 2.8;
        for (int i = 0; i < 5; i++) {                                          // the heap: too high to jump over
            double half = heap / 2 * Math.sqrt(1 - i / 5.0);
            solids.add(new Rect(c - half, c + half, high * i / 5, high * (i + 1) / 5).with(sand, null));
        }
        solids.add(new Rect(c - 0.12, c + 0.12, high, mid).with(sand, null));
        double side = (heap + way) / 2, near = Math.abs(c - side - ctx.anchorU()) <= Math.abs(c + side - ctx.anchorU()) ? c - side : c + side;
        return new WallShape(def.id(), def.displayName(), materialOf(def, ctx), List.copyOf(solids), ctx.halfWidth(), def.thickness(),
                def.speedMult(), near);
    }

    /** Width of the hourglass at {@code t}: 0 = the neck, 1 = the floor or the top; the last fifth is straight. */
    private static double bulb(double t, double neck, double width) {
        return neck + (width - neck) * Math.sin(Math.PI / 2 * Math.min(1, t * 1.25));
    }

    /** Colour gates: one gate per team, in the colour of the team; a gate only lets its own team through. */
    private static WallShape buildGates(WallTypeDef def, WallBuildContext ctx) {
        final double H = heightOf(def, ctx);
        List<String> teams = ctx.teams().isEmpty() ? List.of("T1", "T2", "T3", "T4") : ctx.teams();
        int n = teams.size();
        double slot = Math.max(MIN_GAP, def.gapWidth() * ctx.gapScale()), pillar = Math.max(0.5, num(def, "pillar", 0.8));
        double total = n * slot + (n - 1) * pillar;
        double room = 2 * ctx.maxAbsU();
        if (total > room) { slot = Math.max(1.2, (room - (n - 1) * pillar) / n); total = n * slot + (n - 1) * pillar; }
        double centre = Math.max(-ctx.maxAbsU() + total / 2, Math.min(ctx.maxAbsU() - total / 2, ctx.anchorU()));
        double left = centre - total / 2, h = H;
        List<Rect> solids = new ArrayList<>();
        if (left + ctx.halfWidth() > 0.01) solids.add(new Rect(-ctx.halfWidth(), left, 0, h));
        for (int i = 0; i < n; i++) {
            double u0 = left + i * (slot + pillar);
            String team = teams.get(i);
            String mat = ctx.teamMaterials().getOrDefault(team, "WHITE_CONCRETE");
            solids.add(new Rect(u0, u0 + slot, 0, h).with(mat, team));
            if (i < n - 1) solids.add(new Rect(u0 + slot, u0 + slot + pillar, 0, h));
        }
        double end = left + total;
        if (ctx.halfWidth() - end > 0.01) solids.add(new Rect(end, ctx.halfWidth(), 0, h));
        return new WallShape(def.id(), def.displayName(), materialOf(def, ctx), List.copyOf(solids), ctx.halfWidth(), def.thickness(),
                def.speedMult(), centre);
    }

    /** The height of this wall: `height`, or a random one up to `height-max` (walls are 10-15 blocks high so the shapes show). */
    static double heightOf(WallTypeDef def, WallBuildContext ctx) {
        double base = def.height() > 0 ? def.height() : 12.0;
        double max = num(def, "height-max", base);
        return max > base ? base + ctx.rnd().nextDouble() * (max - base) : base;
    }

    private static double num(WallTypeDef def, String key, double dflt) {
        return def.options().get(key) instanceof Number n ? n.doubleValue() : dflt;
    }


    // ── Shapes cut into a tall wall, half walls, windows, growing gaps, mist, combinations ─────────────────

    /**
     * Stencils: 13 columns x 13 rows, top row first, {@code o} = open, {@code #} = solid. The bottom rows are always a door at the floor
     * (the shape sits on its stem), so every stencil can be walked through. The cell size is wall height / 13 high and 0.9 wide.
     */
    private static final Map<String, String[]> STENCILS = Map.of(
            "heart", new String[]{"#############", "##ooo###ooo##", "#ooooo#ooooo#", "#ooooooooooo#", "#ooooooooooo#", "##ooooooooo##", "###ooooooo###",
                    "####ooooo####", "#####ooo#####", "#####ooo#####", "#####ooo#####", "#####ooo#####", "#####ooo#####"},
            "star", new String[]{"#############", "######o######", "#####ooo#####", "#####ooo#####", "#ooooooooooo#", "##ooooooooo##", "###ooooooo###",
                    "####ooooo####", "###ooo#ooo###", "###ooo#ooo###", "###ooo#ooo###", "###ooo#ooo###", "###ooo#ooo###"},
            "diamond", new String[]{"#############", "######o######", "#####ooo#####", "####ooooo####", "###ooooooo###", "##ooooooooo##", "###ooooooo###",
                    "####ooooo####", "#####ooo#####", "#####ooo#####", "#####ooo#####", "#####ooo#####", "#####ooo#####"},
            "arrow", new String[]{"#############", "######o######", "#####ooo#####", "####ooooo####", "###ooooooo###", "##ooooooooo##", "#####ooo#####",
                    "#####ooo#####", "#####ooo#####", "#####ooo#####", "#####ooo#####", "#####ooo#####", "#####ooo#####"},
            "cross", new String[]{"#############", "#####ooo#####", "#####ooo#####", "#####ooo#####", "#ooooooooooo#", "#ooooooooooo#", "#ooooooooooo#",
                    "#####ooo#####", "#####ooo#####", "#####ooo#####", "#####ooo#####", "#####ooo#####", "#####ooo#####"},
            "castle", new String[]{"#o#o#o#o#o#o#", "#ooooooooooo#", "#ooooooooooo#", "#ooooooooooo#", "#ooooooooooo#", "#ooooooooooo#", "#ooooooooooo#",
                    "#ooooooooooo#", "#ooooooooooo#", "####ooooo####", "####ooooo####", "####ooooo####", "####ooooo####"},
            "keyhole", new String[]{"#############", "####ooooo####", "###ooooooo###", "##ooooooooo##", "##ooooooooo##", "##ooooooooo##", "###ooooooo###",
                    "####ooooo####", "#####ooo#####", "#####ooo#####", "#####ooo#####", "#####ooo#####", "#####ooo#####"},
            "pyramid", new String[]{"#############", "######o######", "######o######", "#####ooo#####", "#####ooo#####", "####ooooo####", "####ooooo####",
                    "###ooooooo###", "###ooooooo###", "##ooooooooo##", "##ooooooooo##", "#ooooooooooo#", "#ooooooooooo#"});

    /** A tall wall with a shape cut out of it that stands on a door: heart, star, diamond, arrow, cross, castle, keyhole, pyramid. */
    private static WallShape buildStencil(WallTypeDef def, WallBuildContext ctx) {
        final double H = heightOf(def, ctx);
        String name = def.options().get("stencil") instanceof String st ? st.toLowerCase(Locale.ROOT) : "heart";
        String[] rows = STENCILS.getOrDefault(name, STENCILS.get("heart"));
        int n = rows.length, cols = rows[0].length();
        double cw = Math.max(0.9, num(def, "cell-width", 0.9) * Math.max(1.0, ctx.gapScale() * 0.95)), ch = H / n;
        double total = cols * cw;
        double centre = GapPlacer.place(1, total, ctx, GAP_SEPARATION).get(0);
        double left = centre - total / 2;
        List<Rect> solids = new ArrayList<>();
        if (left + ctx.halfWidth() > 0.01) solids.add(new Rect(-ctx.halfWidth(), left, 0, H));
        for (int r = 0; r < n; r++) {
            double y0 = (n - 1 - r) * ch, y1 = y0 + ch;
            int c = 0;
            while (c < cols) {
                boolean open = rows[r].charAt(c) == 'o';
                int e = c;
                while (e < cols && (rows[r].charAt(e) == 'o') == open) e++;
                if (!open) solids.add(new Rect(left + c * cw, left + e * cw, y0, y1));
                c = e;
            }
        }
        double end = left + total;
        if (ctx.halfWidth() - end > 0.01) solids.add(new Rect(end, ctx.halfWidth(), 0, H));
        // the main gap: the middle of the longest open run of the bottom row
        String bottom = rows[n - 1];
        int bestStart = 0, bestLen = 0;
        for (int c = 0; c < cols; ) {
            if (bottom.charAt(c) != 'o') { c++; continue; }
            int e = c;
            while (e < cols && bottom.charAt(e) == 'o') e++;
            if (e - c > bestLen) { bestLen = e - c; bestStart = c; }
            c = e;
        }
        double door = left + (bestStart + bestLen / 2.0) * cw;
        return new WallShape(def.id(), def.displayName(), materialOf(def, ctx), List.copyOf(solids), ctx.halfWidth(), def.thickness(),
                def.speedMult(), door);
    }

    /** Half a wall: one side is solid up to a cut near the players, the other side is completely open (or has a high / low bar). */
    private static WallShape buildHalf(WallTypeDef def, WallBuildContext ctx) {
        final double H = heightOf(def, ctx);
        String open = def.options().get("open") instanceof String o ? o.toUpperCase(Locale.ROOT) : "NONE";
        boolean toRight = ctx.rnd().nextBoolean();                       // the open side
        double margin = 1.5 + ctx.rnd().nextDouble() * 3.5;
        double a = Math.max(-ctx.maxAbsU() + 1, Math.min(ctx.maxAbsU() - 1, ctx.anchorU()));
        List<Rect> solids = new ArrayList<>();
        double cut;
        if (toRight) {
            cut = Math.min(a - 1.2, Math.max(-ctx.maxAbsU() + 2, a - margin));
            solids.add(new Rect(-ctx.halfWidth(), cut, 0, H));
            if (open.equals("CROUCH")) solids.add(new Rect(cut, ctx.halfWidth(), HIGH_BOTTOM, H));
            else if (open.equals("JUMP")) solids.add(new Rect(cut, ctx.halfWidth(), 0, LOW_TOP));
        } else {
            cut = Math.max(a + 1.2, Math.min(ctx.maxAbsU() - 2, a + margin));
            if (open.equals("CROUCH")) solids.add(new Rect(-ctx.halfWidth(), cut, HIGH_BOTTOM, H));
            else if (open.equals("JUMP")) solids.add(new Rect(-ctx.halfWidth(), cut, 0, LOW_TOP));
            solids.add(new Rect(cut, ctx.halfWidth(), 0, H));
        }
        solids.sort(Comparator.comparingDouble(Rect::u0));
        return new WallShape(def.id(), def.displayName(), materialOf(def, ctx), List.copyOf(solids), ctx.halfWidth(), def.thickness(),
                def.speedMult(), a);
    }

    /** A window: a low sill (jump over it) and a high lintel; you jump through the opening between them. */
    private static WallShape buildWindow(WallTypeDef def, WallBuildContext ctx) {
        final double H = heightOf(def, ctx);
        double gap = Math.max(MIN_GAP, def.gapWidth() * ctx.gapScale());
        double c = GapPlacer.place(1, gap, ctx, GAP_SEPARATION).get(0);
        double sill = num(def, "sill", LOW_TOP), lintel = num(def, "lintel", 3.2);
        List<Rect> solids = new ArrayList<>(wallAround(ctx.halfWidth(), H, List.of(new double[]{c - gap / 2, c + gap / 2})));
        solids.add(new Rect(c - gap / 2, c + gap / 2, 0, sill));
        solids.add(new Rect(c - gap / 2, c + gap / 2, lintel, H));
        solids.sort(Comparator.comparingDouble(Rect::u0));
        return new WallShape(def.id(), def.displayName(), materialOf(def, ctx), List.copyOf(solids), ctx.halfWidth(), def.thickness(),
                def.speedMult(), c);
    }

    /** The gap is closed when the wall appears and opens up while it comes closer. */
    private static WallShape buildGrowing(WallTypeDef def, WallBuildContext ctx) {
        final double H = heightOf(def, ctx);
        double gap = Math.max(MIN_GAP, def.gapWidth() * ctx.gapScale());
        double c = GapPlacer.place(1, gap, ctx, GAP_SEPARATION).get(0);
        final double from = num(def, "start-scale", 0.0);
        WallMotion m = s -> {
            double w = gap * (from + (1 - from) * smooth(Math.min(1.0, ctx.approach(s) * 1.15)));
            return wallAround(ctx.halfWidth(), H, List.of(new double[]{c - w / 2, c + w / 2}));
        };
        return moving(def, ctx, m, c);
    }

    /** A normal wall that is only drawn when it is close (mist) or that blinks (flicker); it is solid all the time. */
    private static WallShape buildHidden(WallTypeDef def, WallBuildContext ctx) {
        WallShape base = buildHoles(def, ctx);
        final double r = ctx.platformRadius();
        final double near = num(def, "visible-within", 7.0);
        // seconds on, seconds off; a config from before counted in blocks (flicker-period)
        final double blink = num(def, "flicker-seconds", num(def, "flicker-period", 0.0) > 0 ? 1.0 : 0.0);
        WallVisibility v = (s, age) -> {
            if (s > r + near) return false;                                // mist: nothing to see further away
            return blink <= 0 || (long) Math.floor(age / blink + 1e-6) % 2 == 0;       // flicker: starts visible, then off and on
        };
        return base.withVisibility(v);
    }

    /**
     * Two kinds of wall in one. {@code mode: SERIES} puts them one behind the other (a space between them), {@code SPLIT} gives each its own half
     * of the wall. {@code parts} names the types; with a {@code pool} instead, two different types are drawn at random (and the mode too, when
     * {@code mode} is {@code AUTO}).
     */
    private WallShape buildCombo(WallTypeDef def, WallBuildContext ctx) {
        List<String> parts = new ArrayList<>(def.list("parts"));
        String mode = def.options().get("mode") instanceof String m ? m.toUpperCase(Locale.ROOT) : "SERIES";
        List<String> pool = new ArrayList<>(def.list("pool"));
        if (parts.size() < 2 && !pool.isEmpty()) {
            pool.removeIf(id -> get(id) == null || id.equalsIgnoreCase(def.id()));
            java.util.Collections.shuffle(pool, ctx.rnd());
            parts = new ArrayList<>(pool.subList(0, Math.min(2, pool.size())));
        }
        if (mode.equals("AUTO")) mode = ctx.rnd().nextBoolean() ? "SERIES" : "SPLIT";
        if (parts.size() < 2) return build(parts.isEmpty() ? "NORMAL" : parts.get(0), ctx);
        parts = parts.subList(0, 2);
        return mode.equals("SPLIT") ? comboSplit(def, ctx, parts) : comboSeries(def, ctx, parts);
    }

    private static List<Rect> shifted(WallShape sub, double s, double du, double depthOffset) {
        List<Rect> out = new ArrayList<>();
        for (Rect r : sub.solidsAt(s)) {
            double lo = r.hasDepth() ? r.s0() : -sub.thickness() / 2, hi = r.hasDepth() ? r.s1() : sub.thickness() / 2;
            out.add(new Rect(r.u0() + du, r.u1() + du, r.y0(), r.y1(), lo + depthOffset, hi + depthOffset, r.material(), r.gate()));
        }
        return out;
    }

    private WallShape comboSeries(WallTypeDef def, WallBuildContext ctx, List<String> parts) {
        double space = num(def, "space", 1.6);
        List<WallShape> subs = new ArrayList<>();
        double anchor = ctx.anchorU();
        double prevGapWidth = 0;
        for (String id : parts) {
            WallShape sub = build(id, withAnchor(ctx, anchor, prevGapWidth));
            subs.add(sub);
            if (sub.hasGap()) {
                anchor = sub.gapCenter();
                WallTypeDef pd = get(id);
                prevGapWidth = pd == null ? 0 : Math.max(MIN_GAP, pd.gapWidth() * ctx.gapScale());
            }
        }
        double total = space * (subs.size() - 1);
        for (WallShape sub : subs) total += sub.thickness();
        double[] offset = new double[subs.size()];
        double at = -total / 2;                                               // the first part is the front (it hits you first)
        for (int i = 0; i < subs.size(); i++) { offset[i] = at + subs.get(i).thickness() / 2; at += subs.get(i).thickness() + space; }
        double gap = Double.NaN;
        for (WallShape sub : subs) if (sub.hasGap()) gap = sub.gapCenter();
        WallMotion motion = null;
        boolean anyMotion = false;
        for (WallShape sub : subs) anyMotion |= sub.motion() != null;
        if (anyMotion) {
            motion = new WallMotion() {
                @Override public List<Rect> solids(double s) {
                    List<Rect> all = new ArrayList<>();
                    for (int i = 0; i < subs.size(); i++) all.addAll(shifted(subs.get(i), s, 0, offset[i]));
                    return all;
                }
                @Override public double speed(double s) {
                    double v = Double.MAX_VALUE;
                    for (WallShape sub : subs) v = Math.min(v, sub.speedAt(s));
                    return v;
                }
            };
        }
        List<Rect> solids = new ArrayList<>();
        for (int i = 0; i < subs.size(); i++) solids.addAll(shifted(subs.get(i), ctx.spawnS(), 0, offset[i]));
        WallVisibility vis = (s, age) -> { for (WallShape sub : subs) if (!sub.visibleAt(s, age)) return false; return true; };
        return new WallShape(def.id(), def.displayName(), subs.get(0).material(), List.copyOf(solids), ctx.halfWidth(), total, def.speedMult(),
                gap, motion, vis);
    }

    private WallShape comboSplit(WallTypeDef def, WallBuildContext ctx, List<String> parts) {
        double half = ctx.halfWidth() / 2, reachShift = half;
        boolean flip = ctx.rnd().nextBoolean();
        String leftId = flip ? parts.get(1) : parts.get(0), rightId = flip ? parts.get(0) : parts.get(1);
        double maxAbs = ctx.maxAbsU() / 2;
        WallShape left = build(leftId, halfContext(ctx, half, maxAbs, ctx.anchorU() + reachShift));
        WallShape right = build(rightId, halfContext(ctx, half, maxAbs, ctx.anchorU() - reachShift));
        double t = Math.max(left.thickness(), right.thickness());
        double gap = Double.NaN;
        double lg = left.hasGap() ? left.gapCenter() - reachShift : Double.NaN, rg = right.hasGap() ? right.gapCenter() + reachShift : Double.NaN;
        if (!Double.isNaN(lg) && !Double.isNaN(rg)) gap = Math.abs(lg - ctx.anchorU()) <= Math.abs(rg - ctx.anchorU()) ? lg : rg;
        else if (!Double.isNaN(lg)) gap = lg;
        else if (!Double.isNaN(rg)) gap = rg;
        WallMotion motion = null;
        if (left.motion() != null || right.motion() != null) {
            motion = new WallMotion() {
                @Override public List<Rect> solids(double s) {
                    List<Rect> all = new ArrayList<>(shifted(left, s, -reachShift, 0));
                    all.addAll(shifted(right, s, reachShift, 0));
                    return all;
                }
                @Override public double speed(double s) { return Math.min(left.speedAt(s), right.speedAt(s)); }
            };
        }
        List<Rect> solids = new ArrayList<>(shifted(left, ctx.spawnS(), -reachShift, 0));
        solids.addAll(shifted(right, ctx.spawnS(), reachShift, 0));
        WallVisibility vis = (s, age) -> left.visibleAt(s, age) && right.visibleAt(s, age);
        return new WallShape(def.id(), def.displayName(), left.material(), List.copyOf(solids), ctx.halfWidth(), t, def.speedMult(), gap, motion, vis);
    }

    /** Hard to get through: the gap is small, moves, or cannot always be seen. The width is the one from the config: it grows with the players. */
    public boolean hard(WallShape w) {
        WallTypeDef d = get(w.typeId());
        return w.hasGap() && (w.motion() != null || w.visibility() != null || d != null && d.gapWidth() <= 2.0);
    }

    private static WallBuildContext withAnchor(WallBuildContext c, double anchor) { return withAnchor(c, anchor, 0); }

    private static WallBuildContext withAnchor(WallBuildContext c, double anchor, double overlapWidth) {
        return new WallBuildContext(c.halfWidth(), anchor, c.reach(), c.maxAbsU(), c.gapScale(), c.rnd(), c.spawnS(), c.platformRadius(),
                c.teams(), c.teamMaterials(), overlapWidth);
    }

    private static WallBuildContext halfContext(WallBuildContext c, double half, double maxAbs, double anchorLocal) {
        double a = Math.max(-maxAbs, Math.min(maxAbs, anchorLocal));
        return new WallBuildContext(half, a, c.reach(), maxAbs, c.gapScale(), c.rnd(), c.spawnS(), c.platformRadius(), c.teams(), c.teamMaterials());
    }

    /**
     * A round window with two spokes that turn while the wall comes closer and stand still when it arrives. The window is cut off by the
     * floor, so you walk through the free part of the circle; where that part is (left or right of the middle) depends on where the spokes end.
     */
    private static WallShape buildSpinner(WallTypeDef def, WallBuildContext ctx) {
        final double H = heightOf(def, ctx);
        final double R = Math.max(2.4, num(def, "radius", 3.0) * Math.max(1.0, Math.sqrt(ctx.gapScale())));
        final double cy = R * 0.83;                                   // the centre of the circle: the floor cuts the bottom off
        double c = GapPlacer.place(1, R * 1.6, ctx, GAP_SEPARATION).get(0);
        final boolean openRight = ctx.rnd().nextBoolean();
        final double fin = Math.toRadians(openRight ? 45 : 135);       // the spokes at 45/225 degrees leave the lower right free, at 135/315 the lower left
        final double spin = Math.PI * 2 * num(def, "turns", 1.5) * (ctx.rnd().nextBoolean() ? 1 : -1);
        final double halfW = ctx.halfWidth();
        final double centre = c;
        final int strips = (int) Math.ceil((cy + R) / 0.5);
        WallMotion m = s -> {
            List<Rect> out = new ArrayList<>();
            double angle = fin + spin * (1 - smooth(ctx.approach(s)));
            for (int i = 0; i < strips; i++) {
                double y0 = i * 0.5, y1 = y0 + 0.5;
                double far = Math.max(Math.abs(y0 - cy), Math.abs(y1 - cy));
                double hw = far >= R ? 0 : Math.sqrt(R * R - far * far);
                out.add(new Rect(-halfW, centre - hw, y0, y1));
                out.add(new Rect(centre + hw, halfW, y0, y1));
            }
            out.add(new Rect(-halfW, halfW, strips * 0.5, Math.max(H, strips * 0.5 + 0.5)));
            for (int k = 0; k < 2; k++) {
                double a = angle + Math.PI * k;
                for (double d = 0; d <= R - 0.2; d += 0.5) {
                    double px = centre + Math.cos(a) * d, py = cy + Math.sin(a) * d;
                    out.add(new Rect(px - 0.3, px + 0.3, Math.max(0, py - 0.3), py + 0.3));
                }
            }
            return out;
        };
        return moving(def, ctx, m, centre + (openRight ? 1.0 : -1.0));
    }

    /**
     * A wall with a narrow slit and a glowing plate on the platform: step on the plate (anybody) and the slit opens into a wide gate for good.
     * The plate lies away from the lane of the gap, so somebody has to leave the way for it.
     */
    private static WallShape buildPlate(WallTypeDef def, WallBuildContext ctx) {
        final double H = heightOf(def, ctx);
        final double gate = Math.max(MIN_GAP + 1.0, num(def, "gate", 4.6) * Math.max(1.0, ctx.gapScale() * 0.9));
        final double slit = Math.max(1.2, num(def, "slit", 1.4));
        double c = GapPlacer.place(1, gate, ctx, GAP_SEPARATION).get(0);
        double pr = ctx.platformRadius();
        double lane = gate / 2 + 1.5;
        double offset = lane + ctx.rnd().nextDouble() * 2.5;
        double side = ctx.rnd().nextBoolean() ? 1 : -1;
        double pu = c + side * offset;
        if (Math.abs(pu) > pr * 0.6) { side = -side; pu = c + side * offset; }
        pu = Math.max(-pr * 0.6, Math.min(pr * 0.6, pu));
        if (Math.abs(pu - c) < lane) pu = c + (pu >= c ? lane : -lane);
        double ps = (ctx.rnd().nextDouble() - 0.5) * pr * 0.8;
        final double halfW = ctx.halfWidth(), centre = c;
        PlateMotion pm = new PlateMotion(pressed -> {
            double g = pressed ? gate : slit;
            return List.of(new Rect(-halfW, centre - g / 2, 0, H), new Rect(centre + g / 2, halfW, 0, H));
        }, pu, ps, num(def, "plate-radius", 1.3));
        return moving(def, ctx, pm, c);
    }

    /** Height of the low bar of an L slot (jump over it), and where the bar of an H slot starts (sneak under it). */
    private static final double LOW_TOP = 0.7, HIGH_BOTTOM = 1.6;

    /**
     * A row of slots drawn from a motif ("L.H": jump, free, sneak). The main slot (the middle one, or the nearest
     * passable one) sits where {@link GapPlacer} puts the reachable gap; the rest of the wall is solid.
     */
    private static WallShape buildMotif(WallTypeDef def, WallBuildContext ctx) {
        final double H = heightOf(def, ctx);
        List<String> motifs = def.list("motifs");
        String motif = motifs.isEmpty() ? "." : motifs.get(ctx.rnd().nextInt(motifs.size()));
        if (ctx.rnd().nextBoolean()) motif = new StringBuilder(motif).reverse().toString();
        double slot = Math.max(MIN_GAP, def.gapWidth() * ctx.gapScale());
        int n = motif.length();
        int main = n / 2;
        for (int d = 0; d < n; d++) {                          // the passable slot nearest to the middle
            int a = n / 2 - d, b = n / 2 + d;
            if (a >= 0 && motif.charAt(a) != '#' && motif.charAt(a) != 'J') { main = a; break; }       // J needs the charged jump: never the main slot
            if (b < n && motif.charAt(b) != '#' && motif.charAt(b) != 'J') { main = b; break; }
        }
        double mainCenter = GapPlacer.place(1, slot, ctx, GAP_SEPARATION).get(0);
        double left = mainCenter - slot * (main + 0.5);
        double right = left + slot * n;
        if (left < -ctx.maxAbsU()) { right += -ctx.maxAbsU() - left; left = -ctx.maxAbsU(); }
        else if (right > ctx.maxAbsU()) { left -= right - ctx.maxAbsU(); right = ctx.maxAbsU(); }
        if (left < -ctx.halfWidth()) left = -ctx.halfWidth();
        mainCenter = left + slot * (main + 0.5);

        double h = H;
        List<Rect> solids = new ArrayList<>();
        if (left - (-ctx.halfWidth()) > 0.01) solids.add(new Rect(-ctx.halfWidth(), left, 0, h));
        for (int i = 0; i < n; i++) {
            double u0 = left + i * slot, u1 = u0 + slot;
            switch (motif.charAt(i)) {
                case '#' -> solids.add(new Rect(u0, u1, 0, h));
                case 'L' -> solids.add(new Rect(u0, u1, 0, LOW_TOP));
                case 'H' -> solids.add(new Rect(u0, u1, HIGH_BOTTOM, h));
                case 'J' -> solids.add(new Rect(u0, u1, 0, JUMP_TOP));          // a tall bar: only the charged jump clears it
                default -> { }
            }
        }
        double end = left + slot * n;
        if (ctx.halfWidth() - end > 0.01) solids.add(new Rect(end, ctx.halfWidth(), 0, h));
        return new WallShape(def.id(), def.displayName(), materialOf(def, ctx), List.copyOf(solids),
                ctx.halfWidth(), def.thickness(), def.speedMult(), mainCenter);
    }

    private static WallShape buildBar(WallTypeDef def, WallBuildContext ctx) {
        List<Rect> solids = List.of(new Rect(-ctx.halfWidth(), ctx.halfWidth(), def.yMin(), def.yMax()));
        return new WallShape(def.id(), def.displayName(), materialOf(def, ctx), solids,
                ctx.halfWidth(), def.thickness(), def.speedMult(), Double.NaN);
    }
}
