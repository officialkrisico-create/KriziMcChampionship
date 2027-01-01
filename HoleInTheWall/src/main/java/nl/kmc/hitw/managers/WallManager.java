package nl.kmc.hitw.managers;

import nl.kmc.hitw.config.HitwConfig;
import nl.kmc.hitw.models.Arena;
import nl.kmc.hitw.wall.PlateMotion;
import nl.kmc.hitw.wall.Rect;
import nl.kmc.hitw.wall.Wall;
import nl.kmc.hitw.wall.WallBuildContext;
import nl.kmc.hitw.wall.WallShape;
import nl.kmc.hitw.wall.WallSpec;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.entity.Display;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.util.Transformation;
import org.joml.AxisAngle4f;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Owns the walls: spawns them, moves them every tick, draws them, and removes them again.
 *
 * <p>Walls are {@link BlockDisplay} entities (one per solid rectangle), so a wall of any size is a
 * handful of entities rather than thousands of blocks. They are sent to clients with a short
 * teleport-interpolation, aimed slightly ahead, so movement is smooth while the server only
 * updates them every {@code update-ticks}. Collision is NOT physical — it is computed from the
 * wall's geometry (see {@link nl.kmc.hitw.wall.WallCollision}), so it is exact and cheap.
 */
public final class WallManager {

    /** Tag on every wall display, so strays (after a crash/reload) can be found and removed. */
    public static final String TAG = "kmc_hitw_wall";

    private final JavaPlugin plugin;
    private final HitwConfig cfg;
    private final Arena arena;
    private final List<Wall> walls = new ArrayList<>();
    private int nextId = 1;
    private long ticks;

    public WallManager(JavaPlugin plugin, HitwConfig cfg, Arena arena) {
        this.plugin = plugin;
        this.cfg = cfg;
        this.arena = arena;
    }

    public List<Wall> walls() { return walls; }

    /** Distance from the centre at which walls appear (beyond the platform edge, out over the void). */
    public double spawnDistance() { return arena.getRadius() + cfg.spawnMargin; }

    /** Walls are removed once they pass this (negative) distance. */
    public double exitDistance() { return -(arena.getRadius() + cfg.exitMargin); }

    /** Build context for a wall created now. */
    public WallBuildContext context(double anchorU, double reach, double gapScale, Random rnd) {
        return context(anchorU, reach, gapScale, rnd, arena.getLiveRadius(), java.util.List.of(), java.util.Map.of());
    }

    /** As above, for the radius the platform has when the wall crosses it, with the teams that play (left to right as they stand) and the concrete block of each team's colour (team gates). */
    public WallBuildContext context(double anchorU, double reach, double gapScale, Random rnd, int platformRadius,
                                    java.util.List<String> teams, java.util.Map<String, String> teamMaterials) {
        double half = arena.getRadius() + 4;
        return new WallBuildContext(half, anchorU, reach, platformRadius * 0.88, gapScale, rnd,
                spawnDistance(), platformRadius, teams, teamMaterials);
    }

    public Wall spawn(WallSpec spec, WallBuildContext ctx) {
        return spawn(spec, cfg.wallTypes.build(spec.typeId(), ctx), 1.0);
    }

    /** Puts a wall that was built before on its way; {@code pace} slows it down (1 = as fast as the round says). */
    public Wall spawn(WallSpec spec, WallShape shape, double pace) {
        Wall wall = new Wall(nextId++, shape, spec, spawnDistance(), pace);
        createDisplays(wall);
        if (shape.motion() instanceof PlateMotion pm) createPlate(wall, pm);
        walls.add(wall);
        return wall;
    }

    /**
     * Moves every wall one tick. {@code baseSpeed} is the round's current wall speed in blocks/second.
     * Returns the walls that left the arena this tick (already removed).
     */
    public List<Wall> advance(double dtSeconds, double baseSpeed) {
        ticks++;
        List<Wall> gone = new ArrayList<>();
        boolean redraw = ticks % cfg.updateTicks == 0;
        double lookAhead = cfg.updateTicks * dtSeconds;

        for (Wall w : walls) {
            w.age++;
            w.prevS = w.s;
            w.prevAlpha = w.alpha;
            double v = baseSpeed * w.speedFactor * w.shape.speedAt(w.s);
            w.s -= v * dtSeconds;
            w.alpha += w.omega * dtSeconds;

            if (!w.clearedPlatform && w.s + w.shape.thickness() / 2 < -arena.getLiveRadius()) w.clearedPlatform = true;

            if (w.s < exitDistance()) { gone.add(w); continue; }
            if (redraw) updateDisplays(w, w.s - v * lookAhead, w.alpha + w.omega * lookAhead);
        }
        for (Wall w : gone) { removeDisplays(w); walls.remove(w); }
        return gone;
    }

    /** Removes every wall (end of round / game / stop). */
    public void clear() {
        for (Wall w : walls) removeDisplays(w);
        walls.clear();
    }

    /** Removes leftover wall displays in the arena world that no live wall owns (e.g. after a crash). */
    public void removeStrays() {
        World world = arena.getWorld();
        if (world == null) return;
        for (BlockDisplay d : world.getEntitiesByClass(BlockDisplay.class)) {
            if (d.getScoreboardTags().contains(TAG)) d.remove();
        }
    }

    // ── Rendering ─────────────────────────────────────────────────────────────

    private void createDisplays(Wall w) {
        World world = arena.getWorld();
        Material mat = Material.matchMaterial(w.shape.material());
        if (mat == null || !mat.isBlock() || !mat.name().endsWith("_CONCRETE")) mat = Material.ORANGE_CONCRETE;      // every wall is concrete
        var blockData = mat.createBlockData();

        for (Rect r : w.shape.solidsAt(w.s)) {
            Location at = rectLocation(r, w.s, w.alpha);
            float width = (float) Math.max(0.001, r.width()), height = (float) r.height();
            float depth = (float) (r.hasDepth() ? r.s1() - r.s0() : w.shape.thickness());
            Material rm = r.material() == null ? null : Material.matchMaterial(r.material());
            var rectData = rm != null && rm.isBlock() ? rm.createBlockData() : blockData;
            BlockDisplay d = world.spawn(at, BlockDisplay.class, e -> {
                e.setBlock(rectData);
                // Scale the unit block to the rectangle; the translation centres it on the entity so that
                // turning the entity (yaw) turns the wall around its own middle.
                e.setTransformation(new Transformation(
                        new Vector3f(-width / 2f, 0f, -depth / 2f), new AxisAngle4f(),
                        new Vector3f(width, height, depth), new AxisAngle4f()));
                e.setTeleportDuration(cfg.updateTicks);
                e.setBrightness(new Display.Brightness(15, 15));
                e.setViewRange(4f);
                e.setShadowRadius(0f);
                e.setShadowStrength(0f);
                e.setPersistent(false);
                e.addScoreboardTag(TAG);
            });
            w.displaysMutable().add(d);
        }
    }

    private void updateDisplays(Wall w, double s, double alpha) {
        List<Rect> solids = w.shape.solidsAt(s);
        boolean moving = w.shape.motion() != null;
        boolean visible = w.shape.visibleAt(s, w.age / 20.0);                    // a mist wall is only drawn when it is close; it is solid all the time
        List<BlockDisplay> displays = w.displaysMutable();
        for (int i = 0; i < displays.size() && i < solids.size(); i++) {
            BlockDisplay d = displays.get(i);
            if (!d.isValid()) continue;
            Rect r = solids.get(i);
            d.setViewRange(visible ? 4f : 0f);
            if (moving) {                                          // the rectangles change size while the wall travels
                float width = (float) Math.max(0.001, r.width()), height = (float) r.height();
                float depth = (float) (r.hasDepth() ? r.s1() - r.s0() : w.shape.thickness());
                d.setTransformation(new Transformation(new Vector3f(-width / 2f, 0f, -depth / 2f), new AxisAngle4f(),
                        new Vector3f(width, height, depth), new AxisAngle4f()));
            }
            d.teleport(rectLocation(r, s, alpha));
        }
    }

    private void removeDisplays(Wall w) {
        for (BlockDisplay d : w.displaysMutable()) if (d.isValid()) d.remove();
        w.displaysMutable().clear();
        if (w.shape.motion() instanceof PlateMotion pm && pm.display() != null && pm.display().isValid()) pm.display().remove();
    }

    // ── Plates (the plate wall) ───────────────────────────────────────────────

    /** Puts the glowing plate of a plate wall on the platform: red while the slit is shut, green once somebody opened it. */
    private void createPlate(Wall w, PlateMotion pm) {
        World world = arena.getWorld();
        if (world == null) return;
        double nx = Math.cos(w.alpha), nz = Math.sin(w.alpha), lx = -Math.sin(w.alpha), lz = Math.cos(w.alpha);
        double x = arena.centerX() + pm.s * nx + pm.u * lx, z = arena.centerZ() + pm.s * nz + pm.u * lz;
        float size = (float) (pm.radius * 2);
        BlockDisplay d = world.spawn(new Location(world, x, arena.floorY() + 0.02, z), BlockDisplay.class, e -> {
            e.setBlock(Material.RED_CONCRETE.createBlockData());
            e.setTransformation(new Transformation(new Vector3f(-size / 2f, 0f, -size / 2f), new AxisAngle4f(),
                    new Vector3f(size, 0.12f, size), new AxisAngle4f()));
            e.setBrightness(new Display.Brightness(15, 15));
            e.setViewRange(8f);
            e.setShadowRadius(0f);
            e.setPersistent(false);
            e.addScoreboardTag(TAG);
        });
        pm.place(x, z, d);
    }

    /** Opens every plate wall that a player stands on (the player locations are those of the living players). Returns how many opened. */
    public int tickPlates(java.util.Collection<Location> players) {
        int opened = 0;
        for (Wall w : walls) {
            if (!(w.shape.motion() instanceof PlateMotion pm) || pm.pressed()) continue;
            for (Location l : players) {
                if (Math.abs(l.getY() - arena.floorY()) > 2.5 || !pm.covers(l.getX(), l.getZ())) continue;
                pm.press();
                opened++;
                if (pm.display() != null && pm.display().isValid()) pm.display().setBlock(Material.LIME_CONCRETE.createBlockData());
                World world = arena.getWorld();
                if (world != null) {
                    Location at = new Location(world, pm.worldX(), arena.floorY() + 0.5, pm.worldZ());
                    world.playSound(at, org.bukkit.Sound.BLOCK_NOTE_BLOCK_CHIME, 1.2f, 1.5f);
                    world.spawnParticle(org.bukkit.Particle.HAPPY_VILLAGER, at, 20, 0.6, 0.3, 0.6, 0);
                }
                break;
            }
        }
        return opened;
    }

    /**
     * World position of a rectangle's bottom-centre for a wall at distance {@code s} / direction
     * {@code alpha}. The display yaw is {@code alpha + 90°} so the model's X axis runs along the wall.
     */
    private Location rectLocation(Rect r, double s, double alpha) {
        double nx = Math.cos(alpha), nz = Math.sin(alpha);
        double lx = -Math.sin(alpha), lz = Math.cos(alpha);
        double um = (r.u0() + r.u1()) / 2;
        double sd = s + (r.hasDepth() ? (r.s0() + r.s1()) / 2 : 0);        // a slice of a tunnel sits at its own depth
        double x = arena.centerX() + sd * nx + um * lx;
        double z = arena.centerZ() + sd * nz + um * lz;
        return new Location(arena.getWorld(), x, arena.floorY() + r.y0(), z,
                (float) Math.toDegrees(alpha) + 90f, 0f);
    }
}
