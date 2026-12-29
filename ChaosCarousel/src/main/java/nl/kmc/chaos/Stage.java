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
    private final Material[] cells;
    private final BlockDisplay[] tiles = new BlockDisplay[Disc.TILES + 3];
    private final Material[] shown = new Material[Disc.TILES], paint = new Material[Disc.TILES];
    private final List<BlockDisplay> rim = new ArrayList<>(), panels = new ArrayList<>(), roof = new ArrayList<>();
    private final List<ItemDisplay> icons = new ArrayList<>();
    private TextDisplay face;
    private String faceText = "";
    private final Material even, odd, hub;
    /** Extra lift of a tile in the picture (the wave). */
    final double[] lift = new double[Disc.TILES];
    double tower, wheel, wheelSpeed = 0.012;
    private int towerBlocks;
    boolean ice;

    Stage(World world, double cx, double cz, int floorY, Disc disc, Material even, Material odd, Material hub) {
        this.world = world; this.cx = cx; this.cz = cz; this.floorY = floorY; this.disc = disc;
        this.even = even; this.odd = odd; this.hub = hub;
        half = (int) Math.ceil(disc.radius) + 4;
        cells = new Material[(2 * half + 1) * (2 * half + 1)];
    }

    static Material colour(int c) { return COLOURS[c]; }
    Location at(double x, double y, double z) { return new Location(world, cx + x, floorY + 1 + y, cz + z); }

    // ── The blocks you stand on ───────────────────────────────────────────────

    /** Makes the real blocks the same as the tiles. */
    void blocks() {
        for (int x = -half; x <= half; x++) for (int z = -half; z <= half; z++) {
            int i = (x + half) * (2 * half + 1) + z + half;
            Material m = disc.solid(x, z) ? ice ? Material.PACKED_ICE : Material.BARRIER : Material.AIR;
            if (cells[i] == m) continue;
            cells[i] = m;
            block(x, 0, z).setType(m, false);
        }
        int want = (int) Math.floor(tower + 0.01);
        while (towerBlocks > want) { towerLayer(towerBlocks, Material.AIR); towerBlocks--; }
        while (towerBlocks < want) towerLayer(++towerBlocks, Material.BARRIER);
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
            for (int y = 1; y <= 3; y++) { var a = b.getRelative(0, y, 0); if (a.getType() == Material.BARRIER) a.setType(Material.AIR, false); }
        }
    }

    // ── The picture ───────────────────────────────────────────────────────────

    void show() {
        sweep(world);
        for (int t = 0; t < tiles.length; t++) tiles[t] = box(t == 0 || t >= Disc.TILES ? hub : Disc.sector(t) % 2 == 0 ? even : odd);
        for (int i = 0; i < Disc.SECTORS; i++) rim.add(box(i % 2 == 0 ? Material.GOLD_BLOCK : Material.OCHRE_FROGLIGHT));
        for (int i = 0; i < PANELS; i++) {
            panels.add(box(i % 2 == 0 ? Material.PURPLE_CONCRETE : Material.MAGENTA_CONCRETE));
            roof.add(box(i % 2 == 0 ? even : odd));
            icons.add(world.spawn(at(0, 0, 0), ItemDisplay.class, e -> { common(e); e.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.FIXED); e.setItemStack(new ItemStack(Material.NETHER_STAR)); }));
        }
        face = world.spawn(at(0, disc.radius * 0.5 + 9, 0), TextDisplay.class, e -> {
            common(e);
            e.setBillboard(Display.Billboard.CENTER);
            e.setBackgroundColor(Color.fromARGB(0, 0, 0, 0));
            e.setShadowed(true);
            e.setTransformation(new Transformation(new Vector3f(), new Quaternionf(), new Vector3f(9, 9, 9), new Quaternionf()));
        });
        face("§e◕‿◕");
        draw(0);
    }

    private static void common(Display e) {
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
    void plain() { Arrays.fill(paint, null); Arrays.fill(lift, 0); }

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
            double a = disc.tileAngle(t) + disc.speed[r] * ahead, m = disc.middle(t) + disc.slide[t] + disc.slideSpeed[t] * ahead, out = disc.edge[r];
            double small = gone > 0.75 ? Math.max(0.001, (1 - gone) * 4) : 1;
            double y = -0.24 + (Disc.sector(t) % 2) * 0.012 + lift[t] - 14 * gone * gone;
            put(tiles[t], Math.cos(a) * m, y, Math.sin(a) * m, new Quaternionf().rotateY((float) -a).rotateZ((float) (-1.7 * gone)),
                    (disc.edge[r] - disc.edge[r - 1]) * small, 0.5 * small, out * wide * small, STEP);
        }
        look(0);
        double hg = disc.gone(0, ahead), hs = hg > 0.75 ? Math.max(0.001, (1 - hg) * 4) : 1, e = disc.edge[0], a0 = disc.angle[0] + disc.speed[0] * ahead;
        for (int i = 0; i < 4; i++) {
            double h = (0.5 + tower) * hs;
            put(tiles[i == 0 ? 0 : Disc.TILES + i - 1], 0, tower - (0.5 + tower) / 2 + 0.03 + i * 0.004 + lift[0] - 14 * hg * hg, 0, new Quaternionf().rotateY((float) (-a0 - i * Math.PI / 4)),
                    2 * e * hs, h, 2 * e * Math.tan(Math.PI / 8) * hs, STEP);
        }
        double r = disc.reach(), ra = disc.angle[disc.rings] + disc.speed[disc.rings] * ahead;
        for (int i = 0; i < rim.size(); i++) {
            double a = ra + (i + 0.5) * TWO_PI / Disc.SECTORS, m = r + 0.15 + disc.slide[Disc.tile(disc.rings, i)];
            put(rim.get(i), Math.cos(a) * m, -0.45, Math.sin(a) * m, new Quaternionf().rotateY((float) -a), 0.5, 0.6, r * wide, STEP);
        }
        wheel(ahead);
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

    void face(String text) {
        if (text.equals(faceText) || face == null) return;
        faceText = text;
        face.text(net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer.legacySection().deserialize(text));
    }

    /** Where the face of the wheel is. */
    Location eye() { return at(0, disc.radius * 0.5 + 10, 0); }

    // ── Away with it ──────────────────────────────────────────────────────────

    static void sweep(World w) { for (Display d : w.getEntitiesByClass(Display.class)) if (d.getScoreboardTags().contains(TAG)) d.remove(); }

    void clear() {
        sweep(world);
        tower = 0;
        while (towerBlocks > 0) towerLayer(towerBlocks--, Material.AIR);
        idle(world, cx, cz, floorY, disc.radius, even, odd, hub);
    }
}
