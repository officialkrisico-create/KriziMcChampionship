package nl.kmc.hitw.wall;

import java.util.List;
import java.util.Map;

/**
 * Configuration of one wall type, straight from {@code wall-types:} in config.yml. Everything a type
 * does is described by data, so a new variant is usually just a new config entry:
 *
 * <ul>
 *   <li>{@code shape: HOLES} — a full wall with {@code holes} openings of {@code gapWidth} blocks
 *       (NORMAL = 1, DOUBLE_HOLE = 2, SPLIT = several narrow ones); option {@code arch: true} rounds the top of every
 *       hole (looks like an arch, the height of a player is not affected)</li>
 *   <li>{@code shape: BAR} — one solid bar from {@code yMin} to {@code yMax} across the whole width
 *       (LOW = jump over it, HIGH = sneak under it)</li>
 *   <li>{@code shape: MOTIF} — a row of slots of {@code gapWidth} blocks each, drawn from a motif such as
 *       {@code "L.H"}: {@code .} open, {@code L} low bar (jump over it), {@code H} high bar (sneak under it),
 *       {@code #} solid. The rest of the wall is solid. One of the {@code motifs} is picked per wall.</li>
 * </ul>
 * Every type can list {@code materials} (a random one per wall). New shapes can be added in code with
 * {@link WallTypes#registerShape}.
 *
 * @param options everything else from the config entry (motifs, materials, arch ...)
 */
public record WallTypeDef(String id, String shape, String displayName, String material,
                          int holes, double gapWidth, double height,
                          double yMin, double yMax, double thickness, double speedMult,
                          Map<String, Object> options) {

    public WallTypeDef {
        options = options == null ? Map.of() : Map.copyOf(options);
    }

    /** A type without extra options. */
    public WallTypeDef(String id, String shape, String displayName, String material,
                       int holes, double gapWidth, double height,
                       double yMin, double yMax, double thickness, double speedMult) {
        this(id, shape, displayName, material, holes, gapWidth, height, yMin, yMax, thickness, speedMult, Map.of());
    }

    /** A list option as strings (an empty list when it is missing). */
    public List<String> list(String key) {
        Object o = options.get(key);
        if (o instanceof List<?> l) return l.stream().map(String::valueOf).toList();
        if (o instanceof String s && !s.isBlank()) return List.of(s);
        return List.of();
    }

    public boolean flag(String key) { return options.get(key) instanceof Boolean b && b; }
}
