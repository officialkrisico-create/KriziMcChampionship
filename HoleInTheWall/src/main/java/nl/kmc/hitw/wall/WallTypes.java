package nl.kmc.hitw.wall;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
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
        double gap = Math.max(MIN_GAP, def.gapWidth() * ctx.gapScale());
        List<Double> centers = GapPlacer.place(Math.max(1, def.holes()), gap, ctx, GAP_SEPARATION);

        List<Double> sorted = new ArrayList<>(centers);
        sorted.sort(Double::compare);

        List<Rect> solids = new ArrayList<>();
        double cursor = -ctx.halfWidth();
        for (double c : sorted) {
            double start = c - gap / 2, end = c + gap / 2;
            if (start - cursor > 0.01) solids.add(new Rect(cursor, start, 0, def.height()));
            cursor = end;
        }
        if (ctx.halfWidth() - cursor > 0.01) solids.add(new Rect(cursor, ctx.halfWidth(), 0, def.height()));

        if (def.flag("arch") && gap >= 2.8) {                 // the top of every hole narrows a little: an arch, nobody's head is in the way
            for (double c : sorted) {
                solids.add(new Rect(c - gap / 2, c - gap / 2 + 0.7, 2.0, 2.7));
                solids.add(new Rect(c + gap / 2 - 0.7, c + gap / 2, 2.0, 2.7));
            }
            solids.sort(java.util.Comparator.comparingDouble(Rect::u0));
        }

        return new WallShape(def.id(), def.displayName(), materialOf(def, ctx), List.copyOf(solids),
                ctx.halfWidth(), def.thickness(), def.speedMult(), centers.get(0));
    }

    /** One of the type's {@code materials} (random per wall), else its {@code material}. */
    private static String materialOf(WallTypeDef def, WallBuildContext ctx) {
        List<String> mats = def.list("materials");
        return mats.isEmpty() ? def.material() : mats.get(ctx.rnd().nextInt(mats.size()));
    }

    /** Height of the low bar of an L slot (jump over it), and where the bar of an H slot starts (sneak under it). */
    private static final double LOW_TOP = 0.7, HIGH_BOTTOM = 1.6;

    /**
     * A row of slots drawn from a motif ("L.H": jump, free, sneak). The main slot (the middle one, or the nearest
     * passable one) sits where {@link GapPlacer} puts the reachable gap; the rest of the wall is solid.
     */
    private static WallShape buildMotif(WallTypeDef def, WallBuildContext ctx) {
        List<String> motifs = def.list("motifs");
        String motif = motifs.isEmpty() ? "." : motifs.get(ctx.rnd().nextInt(motifs.size()));
        if (ctx.rnd().nextBoolean()) motif = new StringBuilder(motif).reverse().toString();
        double slot = Math.max(MIN_GAP, def.gapWidth() * ctx.gapScale());
        int n = motif.length();
        int main = n / 2;
        for (int d = 0; d < n; d++) {                          // the passable slot nearest to the middle
            int a = n / 2 - d, b = n / 2 + d;
            if (a >= 0 && motif.charAt(a) != '#') { main = a; break; }
            if (b < n && motif.charAt(b) != '#') { main = b; break; }
        }
        double mainCenter = GapPlacer.place(1, slot, ctx, GAP_SEPARATION).get(0);
        double left = mainCenter - slot * (main + 0.5);
        double right = left + slot * n;
        if (left < -ctx.maxAbsU()) { right += -ctx.maxAbsU() - left; left = -ctx.maxAbsU(); }
        else if (right > ctx.maxAbsU()) { left -= right - ctx.maxAbsU(); right = ctx.maxAbsU(); }
        if (left < -ctx.halfWidth()) left = -ctx.halfWidth();
        mainCenter = left + slot * (main + 0.5);

        double h = def.height() > 0 ? def.height() : 5.0;
        List<Rect> solids = new ArrayList<>();
        if (left - (-ctx.halfWidth()) > 0.01) solids.add(new Rect(-ctx.halfWidth(), left, 0, h));
        for (int i = 0; i < n; i++) {
            double u0 = left + i * slot, u1 = u0 + slot;
            switch (motif.charAt(i)) {
                case '#' -> solids.add(new Rect(u0, u1, 0, h));
                case 'L' -> solids.add(new Rect(u0, u1, 0, LOW_TOP));
                case 'H' -> solids.add(new Rect(u0, u1, HIGH_BOTTOM, h));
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
