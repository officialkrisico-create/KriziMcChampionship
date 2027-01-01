package nl.kmc.chaos;

import org.bukkit.*;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.*;
import org.bukkit.inventory.ItemStack;
import org.bukkit.util.Transformation;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.*;

/**
 * Everything you see of the carousel, and the invisible blocks you stand on. All parts are displays that hang in the middle and carry
 * their place in their transformation, so they glide; the real blocks under them are barriers that follow {@link Disc}.
 */
final class Stage {

    static final String TAG = "kmc_chaos";
    /** The picture is sent every so many ticks and glides in between. */
    static final int STEP = 4;
    private static final double TWO_PI = Math.PI * 2;
    static final int PANELS = 8;
    private static final Material[] COLOURS = {Material.RED_CONCRETE, Material.YELLOW_CONCRETE, Material.LIME_CONCRETE, Material.LIGHT_BLUE_CONCRETE};

    final World world;
    final double cx, cz;
    final int floorY;
    final Disc disc;
    private final int half;
    /** What every column of the floor is now: -1 nothing, else its height times two, plus one for ice. */
    private final int[] cells;
    private final BlockDisplay[] tiles = new BlockDisplay[Disc.TILES + 3];
    private final Material[] shown = new Material[Disc.TILES], paint = new Material[Disc.TILES];
    private final List<BlockDisplay> lamps = new ArrayList<>();
    private final List<BlockDisplay> rim = new ArrayList<>(), panels = new ArrayList<>(), roof = new ArrayList<>();
    private final List<ItemDisplay> icons = new ArrayList<>();
    Mask face;
    private final Material even, odd, hub;
    /** Extra lift of a tile in the picture (the wave). */
    final double[] lift = new double[Disc.TILES];
    /** How high a tile stands in the picture (the staircase). */
    final double[] height = new double[Disc.TILES];
    /** Tiles on which something is about to happen: the lamps next to them go red. */
    final boolean[] hot = new boolean[Disc.TILES];
    private final Material[] lampShown = new Material[Disc.SECTORS];
    double tower, wheel, wheelSpeed = 0.012;
    private int towerBlocks;
    boolean ice;

    Stage(World world, double cx, double cz, int floorY, Disc disc, Material even, Material odd, Material hub) {
        this.world = world; this.cx = cx; this.cz = cz; this.floorY = floorY; this.disc = disc;
        this.even = even; this.odd = odd; this.hub = hub;
        half = (int) Math.ceil(disc.radius) + 4;
        cells = new int[(2 * half + 1) * (2 * half + 1)];
        Arrays.fill(cells, -2);
    }

    static Material colour(int c) { return COLOURS[c]; }
    Location at(double x, double y, double z) { return new Location(world, cx + x, floorY + 1 + y, cz + z); }

    // ── The blocks you stand on ───────────────────────────────────────────────

    /** Makes the real blocks the same as the tiles. */
    void blocks() {
        for (int x = -half; x <= half; x++) for (int z = -half; z <= half; z++) {
            int i = (x + half) * (2 * half + 1) + z + half;
            int t = disc.tileAt(x, z), m = t >= 0 && disc.holds(t) ? disc.level[t] * 2 + (ice ? 1 : 0) : -1, was = cells[i];
            if (was == m) continue;
            cells[i] = m;
            int up = m < 0 ? -1 : m / 2;
            for (int y = 0; y <= Math.max(up, was < 0 ? 0 : was / 2); y++) block(x, y, z).setType(y > up ? Material.AIR : ice ? Material.PACKED_ICE : Material.BARRIER, false);
        }
        int want = (int) Math.floor(tower + 0.01);
        while (towerBlocks > want) { towerLayer(towerBlocks, Material.AIR); towerBlocks--; }
        while (towerBlocks < want) towerLayer(++towerBlocks, Material.BARRIER);
    }

    /** Whoever is inside the floor, because a tile came back or a step came up round his legs, is put on top of it. */
    void lift(Player p) {
        Location l = p.getLocation();
        int x = l.getBlockX() - (int) Math.floor(cx), z = l.getBlockZ() - (int) Math.floor(cz);
        if (Math.abs(x) > half || Math.abs(z) > half) return;
        int c = cells[(x + half) * (2 * half + 1) + z + half];
        double h = l.getY() - floorY - 1, top = c / 2;
        if (c < 0 || h < -1 || h > top - 0.02 || h < top - 1.6) return;
        l.setY(floorY + 1 + top + 0.01);
        p.teleport(l, io.papermc.paper.entity.TeleportFlag.Relative.VELOCITY_X, io.papermc.paper.entity.TeleportFlag.Relative.VELOCITY_Z, io.papermc.paper.entity.TeleportFlag.Relative.VELOCITY_ROTATION);
    }

    private org.bukkit.block.Block block(int x, int y, int z) { return world.getBlockAt((int) Math.floor(cx) + x, floorY + y, (int) Math.floor(cz) + z); }

    private void towerLayer(int y, Material m) {
        int r = (int) Math.ceil(disc.edge[0]);
        for (int x = -r; x <= r; x++) for (int z = -r; z <= r; z++) if (Math.hypot(x, z) < disc.edge[0]) block(x, y, z).setType(m, false);
    }

    /** An ordinary round floor, for when no game is running. */
    static void idle(World w, double cx, double cz, int floorY, double radius, Material even, Material odd, Material hub) {
        int h = (int) Math.ceil(radius) + 4;
        Disc d = new Disc(radius);
        for (int x = -h; x <= h; x++) for (int z = -h; z <= h; z++) {
            int t = d.tileAt(x, z);
            var b = w.getBlockAt((int) Math.floor(cx) + x, floorY, (int) Math.floor(cz) + z);
            b.setType(t < 0 ? Material.AIR : t == 0 ? hub : Disc.sector(t) % 2 == 0 ? even : odd, false);
            for (int y = 1; y <= Trick.STAIRS; y++) { var a = b.getRelative(0, y, 0); if (a.getType() == Material.BARRIER) a.setType(Material.AIR, false); }
        }
    }

    // ── The picture ───────────────────────────────────────────────────────────

    void show() {
        sweep(world);
        for (int t = 0; t < tiles.length; t++) tiles[t] = box(t == 0 || t >= Disc.TILES ? hub : Disc.sector(t) % 2 == 0 ? even : odd);
        for (int i = 0; i < Disc.SECTORS; i++) rim.add(box(i % 2 == 0 ? Material.GOLD_BLOCK : Material.OCHRE_FROGLIGHT));
        for (int i = 0; i < Disc.SECTORS; i++) lamps.add(box(Material.SEA_LANTERN));
        for (int i = 0; i < PANELS; i++) {
            panels.add(box(i % 2 == 0 ? Material.PURPLE_CONCRETE : Material.MAGENTA_CONCRETE));
            roof.add(box(i % 2 == 0 ? even : odd));
            icons.add(world.spawn(at(0, 0, 0), ItemDisplay.class, e -> { common(e); e.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.FIXED); e.setItemStack(new ItemStack(Material.NETHER_STAR)); }));
        }
        face = new Mask(this);
        draw(0);
    }

    static void common(Display e) {
        e.setPersistent(false);
        e.addScoreboardTag(TAG);
        e.setBrightness(new Display.Brightness(15, 15));
        e.setViewRange(4f);
        e.setInterpolationDuration(STEP);
    }

    BlockDisplay box(Material m) { return world.spawn(at(0, 0, 0), BlockDisplay.class, e -> { common(e); e.setBlock(m.createBlockData()); }); }

    /** Puts a box of this size with its middle at a point, turned; it glides there in {@code ticks}. */
    static void put(Display d, double x, double y, double z, Quaternionf turn, double sx, double sy, double sz, int ticks) {
        Vector3f corner = turn.transform(new Vector3f((float) sx / 2, (float) sy / 2, (float) sz / 2));
        if (d instanceof ItemDisplay) corner.zero();
        d.setInterpolationDelay(0);
        d.setInterpolationDuration(ticks);
        d.setTransformation(new Transformation(new Vector3f((float) x, (float) y, (float) z).sub(corner), turn, new Vector3f((float) sx, (float) sy, (float) sz), new Quaternionf()));
    }

    /** Gives a tile another look, or null for its own. */
    void paint(int tile, Material m) { paint[tile] = m; }
    void plain() { Arrays.fill(paint, null); Arrays.fill(lift, 0); Arrays.fill(height, 0); Arrays.fill(hot, false); }

    private void look(int t) {
        Material m = paint[t] != null ? paint[t] : ice ? Material.PACKED_ICE : t == 0 ? hub : Disc.sector(t) % 2 == 0 ? even : odd;
        if (shown[t] == m) return;
        shown[t] = m;
        BlockData b = m.createBlockData();
        tiles[t].setBlock(b);
        if (t == 0) for (int i = Disc.TILES; i < tiles.length; i++) tiles[i].setBlock(b);
    }

    /** Sends where everything is in {@code ahead} ticks. */
    void draw(int ahead) {
        double wide = 2 * Math.tan(Math.PI / Disc.SECTORS);
        for (int t = 1; t < Disc.TILES; t++) {
            look(t);
            int r = Disc.ring(t);
            double gone = disc.gone(t, ahead);
            double a = disc.tileAngle(t) + disc.turn(r) * ahead, m = disc.middle(t) + disc.slide[t] + disc.slideSpeed[t] * ahead, out = disc.edge[r];
            double small = gone > 0.75 ? Math.max(0.001, (1 - gone) * 4) : 1;
            double y = -0.24 + (Disc.sector(t) % 2) * 0.012 + lift[t] + height[t] / 2 - 14 * gone * gone;
            double[] o = drifted(t, ahead);
            put(tiles[t], Math.cos(a) * m + o[0], y, Math.sin(a) * m + o[1], new Quaternionf().rotateY((float) -a).rotateZ((float) (-1.7 * gone)),
                    (disc.edge[r] - disc.edge[r - 1]) * small, (0.5 + height[t]) * small, out * wide * small, STEP);
        }
        look(0);
        double hg = disc.gone(0, ahead), hs = hg > 0.75 ? Math.max(0.001, (1 - hg) * 4) : 1, e = disc.edge[0], a0 = disc.angle[0] + disc.speed[0] * ahead;
        for (int i = 0; i < 4; i++) {
            double h = (0.5 + tower) * hs;
            put(tiles[i == 0 ? 0 : Disc.TILES + i - 1], 0, tower - (0.5 + tower) / 2 + 0.03 + i * 0.004 + lift[0] - 14 * hg * hg, 0, new Quaternionf().rotateY((float) (-a0 - i * Math.PI / 4)),
                    2 * e * hs, h, 2 * e * Math.tan(Math.PI / 8) * hs, STEP);
        }
        double r = disc.reach(), ra = disc.angle[disc.rings] + disc.turn(disc.rings) * ahead;
        for (int i = 0; i < rim.size(); i++) {
            int t = Disc.tile(disc.rings, i);
            double a = ra + (i + 0.5) * TWO_PI / Disc.SECTORS, m = r + 0.15 + disc.slide[t];
            double[] o = drifted(t, ahead);
            put(lamps.get(i), Math.cos(a) * (m + 0.35) + o[0], height[t] + 0.12, Math.sin(a) * (m + 0.35) + o[1], new Quaternionf().rotateY((float) -a), 0.55, 0.55, 0.9, STEP);
            put(rim.get(i), Math.cos(a) * m + o[0], -0.45, Math.sin(a) * m + o[1], new Quaternionf().rotateY((float) -a), 0.5, 0.6, r * wide, STEP);
        }
        wheel(ahead);
    }

    /** How far the slice of a tile has drifted. */
    private double[] drifted(int tile, int ahead) {
        double k = disc.split + disc.splitSpeed * ahead;
        if (k < 0.001) return new double[2];
        double a = disc.sliceAngle(disc.slice(tile)) + disc.turn(1) * ahead;
        return new double[]{Math.cos(a) * k, Math.sin(a) * k};
    }

    /** Lights the lamps on the edge: red where danger comes, otherwise a light that runs round. */
    void lamps(java.util.function.BiPredicate<Double, Double> danger, int now) {
        double ra = disc.angle[disc.rings], r = disc.reach();
        for (int i = 0; i < lamps.size(); i++) {
            boolean red = false;
            for (int ring = 1; ring <= disc.rings; ring++) { int t = Disc.tile(ring, i); red |= hot[t] || disc.isOpen(t); }
            double a = ra + (i + 0.5) * TWO_PI / Disc.SECTORS;
            red |= danger.test(Math.cos(a) * r, Math.sin(a) * r);
            Material m = red ? now / 4 % 2 == 0 ? Material.RED_CONCRETE : Material.REDSTONE_BLOCK : (i + now / 4) % 4 == 0 ? Material.OCHRE_FROGLIGHT : Material.SEA_LANTERN;
            if (m != lampShown[i]) { lampShown[i] = m; lamps.get(i).setBlock(m.createBlockData()); }
        }
    }

    boolean redLamp(int i) { return lampShown[i] == Material.RED_CONCRETE || lampShown[i] == Material.REDSTONE_BLOCK; }

    /** A bar from one point to another. */
    static void line(Display d, Vector3f a, Vector3f b, double wide, int ticks) {
        Vector3f way = new Vector3f(b).sub(a);
        float len = Math.max(0.01f, way.length());
        put(d, (a.x + b.x) / 2, (a.y + b.y) / 2, (a.z + b.z) / 2, new Quaternionf().rotationTo(new Vector3f(1, 0, 0), way.div(len)), len, wide, wide, ticks);
    }

    /** The wheel hangs above the middle: eight panels that all show the same rule when it stops, so everybody can read it. */
    private void wheel(int ahead) {
        double size = Math.max(3.4, disc.radius * 0.26), y = disc.radius * 0.5 + 2, tall = size * 0.8, wide = 2 * size * Math.tan(Math.PI / PANELS);
        for (int i = 0; i < PANELS; i++) {
            double a = wheel + wheelSpeed * ahead + i * TWO_PI / PANELS;
            Quaternionf q = new Quaternionf().rotateY((float) -a);
            put(panels.get(i), Math.cos(a) * size, y, Math.sin(a) * size, new Quaternionf(q), 0.3, tall, wide, STEP);
            put(icons.get(i), Math.cos(a) * (size + 0.35), y, Math.sin(a) * (size + 0.35), new Quaternionf(q).rotateY((float) (Math.PI / 2)), tall * 0.8, tall * 0.8, tall * 0.8, STEP);
            double rr = size + 1.2;
            put(roof.get(i), Math.cos(a) * rr / 2, y + tall / 2 + 0.9, Math.sin(a) * rr / 2, new Quaternionf(q).rotateZ(-0.38f), rr, 0.25, 2 * rr * Math.tan(Math.PI / PANELS), STEP);
        }
    }

    /** The items on the panels: the list goes round them. */
    void icons(List<Material> list) {
        for (int i = 0; i < icons.size(); i++) icons.get(i).setItemStack(new ItemStack(list.get(i % list.size())));
    }

    /** Where the face of the wheel is. */
    Location eye() { return at(0, disc.radius * 0.5 + 14, 0); }

    // ── Away with it ──────────────────────────────────────────────────────────

    static void sweep(World w) { for (Entity d : w.getEntities()) if (d.getScoreboardTags().contains(TAG)) d.remove(); }

    void clear() {
        sweep(world);
        disc.closeAll();
        for (int x = -half; x <= half; x++) for (int z = -half; z <= half; z++) for (int i = (x + half) * (2 * half + 1) + z + half, y = 1; y <= cells[i] / 2; y++) block(x, y, z).setType(Material.AIR, false);
        tower = 0;
        while (towerBlocks > 0) towerLayer(towerBlocks--, Material.AIR);
        idle(world, cx, cz, floorY, disc.radius, even, odd, hub);
    }
}
