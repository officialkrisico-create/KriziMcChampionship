package nl.kmc.knockout;

import nl.kmc.kmccore.fx.Boxes;
import nl.kmc.kmccore.fx.Effects;
import nl.kmc.kmccore.fx.FxMath;
import org.bukkit.*;
import org.bukkit.entity.*;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.util.Vector;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.*;
import java.util.function.BooleanSupplier;

import static org.bukkit.Material.*;

/**
 * Everything you see in Knockout Kings that is not a block: the percentages, the crown and its spotlight, the eyes in the dark, the giant
 * weapons, the record, the cannons and what comes rolling and running over the platform. The game calls {@link #tick} every two ticks.
 */
final class RingShow {

    private final JavaPlugin plugin;
    final World world;
    final Location middle;                                              // of the platform, on top
    final double half;
    final Effects fx;
    private final Random rnd = new Random();
    private final Map<UUID, TextDisplay> labels = new HashMap<>();
    private final List<BlockDisplay> crown = new ArrayList<>(), light = new ArrayList<>(), disc = new ArrayList<>();
    private final Map<UUID, List<BlockDisplay>> eyes = new HashMap<>();
    private final List<Cannon> cannons = new ArrayList<>();
    private final List<Swing> swings = new ArrayList<>();
    private final List<Entity> extra = new ArrayList<>();
    private UUID king;
    private double turn;
    private int now;

    RingShow(JavaPlugin plugin, Location middle, double half, boolean withCannons, BooleanSupplier paused) {
        this.plugin = plugin; this.middle = middle; this.half = half; world = middle.getWorld();
        fx = new Effects(plugin, paused);
        if (withCannons) for (int i = 0; i < 4; i++) cannons.add(new Cannon((i % 2 * 2 - 1) * (half + 1.5), (i / 2 * 2 - 1) * (half + 1.5)));
    }

    private double x(Player p) { return p.getX() - middle.getX(); }
    private double y(Player p) { return p.getY() - middle.getY(); }
    private double z(Player p) { return p.getZ() - middle.getZ(); }

    void tick(Collection<Player> in) {
        now += 2;
        Set<UUID> here = new HashSet<>();
        for (Player p : in) {
            here.add(p.getUniqueId());
            TextDisplay d = labels.get(p.getUniqueId());
            if (d != null) d.teleport(p.getLocation().add(0, p.isSneaking() ? 2.3 : 2.55, 0).setRotation(0, 0));
        }
        labels.entrySet().removeIf(e -> { if (here.contains(e.getKey())) return false; e.getValue().remove(); return true; });
        eyes.entrySet().removeIf(e -> { if (here.contains(e.getKey())) return false; e.getValue().forEach(Entity::remove); return true; });
        for (Player p : in) { List<BlockDisplay> l = eyes.get(p.getUniqueId()); if (l != null) look(p, l); }
        wear(king == null || !here.contains(king) ? null : Bukkit.getPlayer(king));
        for (Iterator<Swing> it = swings.iterator(); it.hasNext(); ) if (!it.next().run()) it.remove();
        cannons.forEach(Cannon::tick);
    }

    // ── Percentages ───────────────────────────────────────────────────────────

    void percent(Player p, int percent) {
        TextDisplay d = labels.get(p.getUniqueId());
        if (d == null) {
            d = world.spawn(p.getLocation().add(0, 2.55, 0).setRotation(0, 0), TextDisplay.class, t -> {
                Boxes.common(t);
                t.setBillboard(Display.Billboard.CENTER);
                t.setTeleportDuration(3);
                t.setBackgroundColor(Color.fromARGB(0, 0, 0, 0));
                t.setShadowed(true);
            });
            labels.put(p.getUniqueId(), d);
        }
        p.hideEntity(plugin, d);
        float size = (float) Math.min(2.2, 1 + percent / 150.0);
        d.setInterpolationDelay(0);
        d.setInterpolationDuration(4);
        d.setTransformation(new org.bukkit.util.Transformation(new Vector3f(), new Quaternionf(), new Vector3f(size), new Quaternionf()));
        d.text(net.kyori.adventure.text.Component.text(percent == 0 ? "" : KingMath.colour(percent) + "§l" + percent + "%"));
    }

    // ── The crown ─────────────────────────────────────────────────────────────

    /** Who wears the crown from now on (null = nobody). */
    void crown(Player p) {
        king = p == null ? null : p.getUniqueId();
        crown.forEach(Entity::remove); crown.clear();
        light.forEach(Entity::remove); light.clear();
        if (p == null) return;
        for (int i = 0; i < 8; i++) crown.add(Boxes.block(middle, GOLD_BLOCK));
        crown.add(Boxes.block(middle, REDSTONE_BLOCK));
        light.add(Boxes.block(middle, YELLOW_STAINED_GLASS)); light.add(Boxes.block(middle, WHITE_STAINED_GLASS));
        for (Entity e : crown) p.hideEntity(plugin, e);                                     // it would hang in front of his own eyes
        for (Entity e : light) p.hideEntity(plugin, e);
        world.playSound(p.getLocation(), Sound.ITEM_ARMOR_EQUIP_GOLD, 1.5f, 1.2f);
        fx.beam(p.getLocation(), 16, 1.2, 20, GOLD_BLOCK, YELLOW_STAINED_GLASS);
    }

    UUID king() { return king; }

    private void wear(Player p) {
        if (crown.isEmpty()) return;
        if (p == null || p.isInvisible()) { for (var d : crown) Boxes.hide(d); for (var d : light) Boxes.hide(d); return; }
        double yaw = Math.toRadians(p.getLocation().getYaw()), top = y(p) + (p.isSneaking() ? 1.55 : 1.9);
        Quaternionf q = new Quaternionf().rotateY((float) -yaw);
        for (int i = 0; i < 4; i++) {
            Quaternionf s = new Quaternionf(q).rotateY((float) (i * Math.PI / 2));
            Vector3f side = s.transform(new Vector3f(0, 0.08f, 0.29f)), point = s.transform(new Vector3f(0.27f, 0.26f, 0.29f));
            Boxes.put(crown.get(i), x(p) + side.x, top + side.y, z(p) + side.z, s, 0.62, 0.16, 0.06, 2);
            Boxes.put(crown.get(4 + i), x(p) + point.x, top + point.y, z(p) + point.z, s, 0.1, 0.22, 0.1, 2);
        }
        Vector3f gem = q.transform(new Vector3f(0, 0.1f, 0.33f));
        Boxes.put(crown.get(8), x(p) + gem.x, top + gem.y, z(p) + gem.z, q, 0.12, 0.12, 0.05, 2);
        Boxes.put(light.get(0), x(p), y(p) + 14, z(p), new Quaternionf().rotateY(now * 0.02f), 1.1, 22, 1.1, 2);           // from above his head, so it does not hide him
        Boxes.put(light.get(1), x(p), y(p) + 0.03, z(p), new Quaternionf().rotateY(now * -0.02f), 2.6, 0.04, 2.6, 2);
    }

    // ── Lights out ────────────────────────────────────────────────────────────

    void eyes(Player p) {
        if (eyes.containsKey(p.getUniqueId())) return;
        List<BlockDisplay> l = List.of(Boxes.block(middle, SEA_LANTERN), Boxes.block(middle, SEA_LANTERN));
        for (Entity e : l) p.hideEntity(plugin, e);
        eyes.put(p.getUniqueId(), l);
        TextDisplay d = labels.get(p.getUniqueId());
        if (d != null) d.setViewRange(0);
    }

    void eyesOff() {
        eyes.values().forEach(l -> l.forEach(Entity::remove));
        eyes.clear();
        labels.values().forEach(d -> d.setViewRange(2.5f));
    }

    private void look(Player p, List<BlockDisplay> l) {
        Location e = p.getEyeLocation();
        Quaternionf q = new Quaternionf().rotateY((float) -Math.toRadians(e.getYaw())).rotateX((float) Math.toRadians(e.getPitch()));
        boolean blink = (now + p.getEntityId() * 7) % 90 < 4;
        for (int i = 0; i < 2; i++) {
            Vector3f o = q.transform(new Vector3f(i == 0 ? 0.13f : -0.13f, 0.05f, 0.26f));
            Boxes.put(l.get(i), e.getX() - middle.getX() + o.x, e.getY() - middle.getY() + o.y, e.getZ() - middle.getZ() + o.z, q, 0.16, blink ? 0.02 : 0.13, 0.04, 2);
        }
    }

    // ── Giant weapons ─────────────────────────────────────────────────────────

    /** The blow: for a moment the weapon is as big as a player, and it goes right through him. */
    void swing(Player a, Player v, Weapon w) {
        if (w == Weapon.STICK || w == Weapon.ROD || swings.size() > 12) return;
        swings.add(new Swing(a.getLocation().add(0, 1.2, 0), Math.atan2(v.getX() - a.getX(), v.getZ() - a.getZ()), w));
    }

    private final class Swing {
        final List<Display> parts = new ArrayList<>();
        final double yaw;
        final Weapon w;
        int age = -2;

        Swing(Location from, double yaw, Weapon w) {
            this.yaw = yaw; this.w = w;
            switch (w) {
                case HAMMER -> { for (Material m : new Material[]{SPRUCE_PLANKS, IRON_BLOCK, GOLD_BLOCK, GOLD_BLOCK}) parts.add(Boxes.block(from, m)); }
                case PAN -> { for (Material m : new Material[]{SPRUCE_PLANKS, BLACK_CONCRETE, BLACK_CONCRETE, GRAY_CONCRETE}) parts.add(Boxes.block(from, m)); }
                case PILLOW -> { for (Material m : new Material[]{WHITE_WOOL, LIGHT_BLUE_WOOL}) parts.add(Boxes.block(from, m)); }
                default -> { ItemDisplay d = Boxes.item(from, COD); d.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.FIXED); parts.add(d); }
            }
        }

        boolean run() {
            age += 2;
            if (age > 12) { parts.forEach(Entity::remove); return false; }
            double t = Math.min(1, age / 6.0), size = age > 8 ? Math.max(0.01, (14 - age) / 6.0) : 1;
            Quaternionf q = new Quaternionf().rotateY((float) yaw);
            if (w == Weapon.HAMMER) q.rotateX((float) (-1.7 + t * 1.75)); else q.rotateY((float) (1.5 - t * 2.2)).rotateX((float) (w == Weapon.PAN ? 0.5 - t * 0.8 : 0));
            switch (w) {                                                                   // along z is away from the hands
                case HAMMER -> { box(0, q, 0, 0, 1.4, 0.2, 0.2, 2.8, size); box(1, q, 0, 0, 2.7, 1.2, 2.2, 1.2, size); box(2, q, 0, 0.8, 2.7, 1.32, 0.25, 1.32, size); box(3, q, 0, -0.8, 2.7, 1.32, 0.25, 1.32, size); }
                case PAN -> { box(0, q, 0, 0, 0.7, 0.2, 0.2, 1.4, size); for (int i = 1; i < 3; i++) turned(i, q, 2.2, i * 0.785, 1.7, size); box(3, q, -0.14, 0, 2.2, 0.06, 1.2, 1.2, size); }
                case PILLOW -> { box(0, q, 0, 0, 1.7, 0.55, 1.2, 1.9, size); box(1, q, 0, 0, 1.7, 0.4, 1.32, 2.02, size); }
                default -> { Vector3f p = q.transform(new Vector3f(0, 0, 1.8f)); Boxes.put(parts.get(0), p.x, p.y, p.z, new Quaternionf(q).rotateY((float) (Math.PI / 2)), 3 * size, 3 * size, 3 * size, 2); }
            }
            return true;
        }

        private void box(int i, Quaternionf q, double x, double y, double z, double sx, double sy, double sz, double size) {
            Vector3f p = q.transform(new Vector3f((float) x, (float) y, (float) z));
            Boxes.put(parts.get(i), p.x, p.y, p.z, q, sx * size, sy * size, sz * size, 2);
        }

        private void turned(int i, Quaternionf q, double z, double a, double s, double size) {
            Vector3f p = q.transform(new Vector3f(0, 0, (float) z));
            Boxes.put(parts.get(i), p.x, p.y, p.z, new Quaternionf(q).rotateX((float) a), 0.22, s * size, s * size, 2);
        }
    }

    // ── The record ────────────────────────────────────────────────────────────

    private static final int STRIPS = 12, GROOVE = 20;

    void record(boolean on) {
        disc.forEach(Entity::remove);
        disc.clear();
        if (!on) return;
        turn = 0;
        for (int i = 0; i < STRIPS; i++) disc.add(Boxes.block(middle, BLACK_CONCRETE));
        for (int i = 0; i < 3 * GROOVE; i++) disc.add(Boxes.block(middle, GRAY_CONCRETE));
        for (int i = 0; i < 5; i++) disc.add(Boxes.block(middle, i < 4 ? ORANGE_CONCRETE : WHITE_CONCRETE));
        spin(0, 0);
        world.playSound(middle, Sound.BLOCK_GRINDSTONE_USE, 2f, 0.5f);
    }

    /** Turns the record by this angle; it glides there in {@code ticks}. */
    void spin(double by, int ticks) {
        if (disc.isEmpty()) return;
        turn += by;
        double r = half - 0.3;
        for (int i = 0; i < STRIPS; i++) flat(i, 0, 0, 0.02 + i * 0.0015, i * Math.PI / STRIPS, 2 * r, Math.PI * r / STRIPS + 0.1, ticks);
        for (int k = 0; k < 3; k++) for (int i = 0; i < GROOVE; i++) {
            double far = r * (0.42 + k * 0.2), a = i * 2 * Math.PI / GROOVE;
            flat(STRIPS + k * GROOVE + i, Math.sin(a) * far, Math.cos(a) * far, 0.045, a, 2 * far * Math.tan(Math.PI / GROOVE), 0.22, ticks);
        }
        int at = STRIPS + 3 * GROOVE;
        for (int i = 0; i < 4; i++) flat(at + i, 0, 0, 0.05 + i * 0.0015, i * Math.PI / 4, 9.6, 4, ticks);
        flat(at + 4, 3.4, 0, 0.065, 0, 1.6, 0.7, ticks);
    }

    private void flat(int i, double x, double z, double y, double a, double long_, double wide, int ticks) {
        double c = Math.cos(turn), n = Math.sin(turn);
        Boxes.put(disc.get(i), x * c + z * n, y, z * c - x * n, new Quaternionf().rotateY((float) (a + turn)), long_, 0.02, wide, ticks);
    }

    // ── The cannons ───────────────────────────────────────────────────────────

    /** Where the ball comes out of the cannon that is nearest to the target, turned towards it. */
    Location mouth(Location target) {
        Cannon c = cannons.stream().max(Comparator.comparingDouble(k -> k.at.distanceSquared(target))).orElse(null);       // the far side: a real flight
        if (c == null) return null;
        c.aim(target);
        Location l = c.at.clone().add(c.dir.x * 2, 2.6, c.dir.z * 2);
        l.setDirection(target.toVector().subtract(l.toVector()));
        return l;
    }

    void fire(Location from) {
        Cannon c = cannons.stream().min(Comparator.comparingDouble(k -> k.at.distanceSquared(from))).orElse(null);
        if (c == null) return;
        c.kick = 10;
        world.playSound(from, Sound.ENTITY_GENERIC_EXPLODE, 1.6f, 1.3f);
        world.spawnParticle(Particle.LARGE_SMOKE, from, 25, 0.3, 0.3, 0.3, 0.08);
        world.spawnParticle(Particle.FLAME, from, 15, 0.2, 0.2, 0.2, 0.1);
    }

    private final class Cannon {
        final Location at;
        final List<BlockDisplay> parts = new ArrayList<>();
        Vector3f dir;
        int kick;
        boolean moved = true;

        Cannon(double x, double z) {
            at = middle.clone().add(x, 0, z);
            for (int i = 0; i < 4 && !at.getBlock().isPassable(); i++) at.add(0, 1, 0);       // on top of what stands in the corner
            dir = new Vector3f((float) -x, 0, (float) -z).normalize();
            for (Material m : new Material[]{BLACK_CONCRETE, BLACK_CONCRETE, GOLD_BLOCK, SPRUCE_PLANKS, SPRUCE_PLANKS, SPRUCE_PLANKS, SPRUCE_PLANKS}) parts.add(Boxes.block(at, m));
        }

        void aim(Location to) { dir = new Vector3f((float) (to.getX() - at.getX()), 0, (float) (to.getZ() - at.getZ())).normalize(); moved = true; }

        void tick() {
            if (!moved && kick == 0) return;
            moved = false;
            kick = Math.max(0, kick - 2);
            double back = kick * 0.09;
            Quaternionf q = new Quaternionf().rotateY((float) Math.atan2(dir.x, dir.z)), up = new Quaternionf(q).rotateX(-0.55f);
            for (int i = 0; i < 2; i++) put(i, up, 0, 1, 0.6 - back, new Quaternionf(up).rotateZ(i * 0.785f), 1.2, 1.2, 3.4);
            put(2, up, 0, 1, 2.2 - back, up, 1.6, 1.6, 0.4);
            for (int i = 0; i < 4; i++) put(3 + i, q, i < 2 ? 0.95 : -0.95, 0.75, -back, new Quaternionf(q).rotateX(i % 2 * 0.785f), 0.3, 1.5, 1.5);
        }

        private void put(int i, Quaternionf q, double x, double y, double z, Quaternionf turn, double sx, double sy, double sz) {
            Vector3f p = q.transform(new Vector3f((float) x, 0, (float) z));
            Boxes.put(parts.get(i), p.x, p.y + y, p.z, turn, sx, sy, sz, 2);
        }
    }

    // ── What comes over the platform ──────────────────────────────────────────

    /** Something that crosses the platform and takes people along. */
    interface Hit { void on(Player p, Vector push); }

    /** Runs every two ticks until it is over; the game keeps the list. */
    interface Act { boolean run(Collection<Player> in); void end(); }

    /** A herd of coloured sheep runs from one side to the other. */
    Act sheep(double dx, double dz, Hit hit) {
        List<Sheep> herd = new ArrayList<>();
        double[][] at = new double[14][];
        DyeColor[] dye = DyeColor.values();
        double lane = (rnd.nextDouble() - 0.5) * half * 0.8;
        for (int i = 0; i < at.length; i++) {
            at[i] = new double[]{-half - rnd.nextDouble() * 9, lane + (i % 7 - 3) * 1.7 + (rnd.nextDouble() - 0.5) * 0.6, rnd.nextDouble() * 6};
            int k = i;
            herd.add(world.spawn(place(at[i], dx, dz), Sheep.class, e -> {
                e.setAI(false); e.setSilent(true); e.setGravity(false); e.setCollidable(false); e.setPersistent(false); e.setRemoveWhenFarAway(false); e.setInvulnerable(true);
                e.addScoreboardTag(Boxes.TAG); e.setAdult(); e.setColor(dye[(k * 5 + 1) % dye.length]);
            }));
        }
        extra.addAll(herd);
        return new Act() {
            int age;
            @Override public boolean run(Collection<Player> in) {
                age += 2;
                boolean more = false;
                for (int i = 0; i < at.length; i++) {
                    at[i][0] += 0.9;
                    if (at[i][0] < half + 1.5) more = true;
                    else if (herd.get(i).isValid()) { world.spawnParticle(Particle.POOF, herd.get(i).getLocation().add(0, 0.6, 0), 6, 0.3, 0.3, 0.3, 0.02); herd.get(i).remove(); }
                    if (!herd.get(i).isValid()) continue;
                    herd.get(i).teleport(place(at[i], dx, dz));
                    Location s = herd.get(i).getLocation();
                    for (Player p : in) if (p.getLocation().distanceSquared(s) < 1.7) hit.on(p, new Vector(dx * 1.05, 0.45, dz * 1.05));
                }
                if (age % 8 == 0) { Sheep s = herd.get(rnd.nextInt(herd.size())); if (s.isValid()) world.playSound(s.getLocation(), Sound.ENTITY_SHEEP_AMBIENT, 1.6f, 0.8f + rnd.nextFloat() * 0.6f); }
                return more && age < 160;
            }
            @Override public void end() { herd.forEach(Entity::remove); extra.removeAll(herd); }
        };
    }

    private Location place(double[] a, double dx, double dz) {
        double hop = a[0] < -half - 0.5 ? 0 : Math.abs(Math.sin((a[0] + a[2]) * 0.8)) * 0.7;
        Location l = middle.clone().add(dx * a[0] - dz * a[1], hop, dz * a[0] + dx * a[1]);
        l.setYaw((float) Math.toDegrees(Math.atan2(-dx, dz)));
        return l;
    }

    /** Rocks that roll down while the floor leans. */
    Act rocks(double dx, double dz, int ticks, Hit hit) {
        int n = 7;
        List<BlockDisplay> rocks = new ArrayList<>();
        double[][] at = new double[n][];
        for (int i = 0; i < n; i++) {
            at[i] = new double[]{-half - 2 - i * 5.5, (rnd.nextDouble() - 0.5) * half * 1.7, 1.1 + rnd.nextDouble() * 0.9, 0.25};
            rocks.add(Boxes.block(middle, i % 2 == 0 ? BASALT : MAGMA_BLOCK));
        }
        extra.addAll(rocks);
        return new Act() {
            int age;
            @Override public boolean run(Collection<Player> in) {
                age += 2;
                for (int i = 0; i < n; i++) {
                    double[] a = at[i];
                    a[3] = Math.min(0.62, a[3] + 0.008);
                    a[0] += a[3] * 2;
                    double r = a[2] / 2, down = a[0] > half + 0.5 ? Math.pow(a[0] - half - 0.5, 2) * 0.12 : 0, x = dx * a[0] - dz * a[1], z = dz * a[0] + dx * a[1];
                    if (a[0] < -half) { Boxes.hide(rocks.get(i)); continue; }
                    if (down > 24) { a[0] = -half - 1; a[1] = (rnd.nextDouble() - 0.5) * half * 1.7; a[3] = 0.25; Boxes.hide(rocks.get(i)); continue; }
                    Boxes.put(rocks.get(i), x, r * 1.15 - down, z, new Quaternionf().rotateAxis((float) (a[0] / r), (float) dz, 0, (float) -dx).rotateXYZ(0.3f, i, 0.2f), a[2], a[2], a[2], 2);
                    for (Player p : in) if (down == 0 && Math.hypot(x(p) - x, z(p) - z) < r + 0.45 && y(p) < a[2]) hit.on(p, new Vector(dx * 0.75, 0.4, dz * 0.75));
                }
                return age < ticks;
            }
            @Override public void end() { rocks.forEach(Entity::remove); extra.removeAll(rocks); }
        };
    }

    void clear() {
        labels.values().forEach(Entity::remove); labels.clear();
        eyes.values().forEach(l -> l.forEach(Entity::remove)); eyes.clear();
        crown.forEach(Entity::remove); light.forEach(Entity::remove); disc.forEach(Entity::remove);
        crown.clear(); light.clear(); disc.clear();
        swings.forEach(s -> s.parts.forEach(Entity::remove)); swings.clear();
        cannons.forEach(c -> c.parts.forEach(Entity::remove)); cannons.clear();
        extra.forEach(Entity::remove); extra.clear();
        fx.clear();
    }

    /** Turns the pieces of a broken floor into blocks of at most this long, so it does not fall as one plank. */
    static List<FxMath.Slab> chop(List<FxMath.Slab> of, int max) {
        List<FxMath.Slab> out = new ArrayList<>();
        for (var s : of) for (int x = 0; x < s.w(); x += max) for (int z = 0; z < s.d(); z += max)
            out.add(new FxMath.Slab(s.x() + x, s.z() + z, Math.min(max, s.w() - x), Math.min(max, s.d() - z), s.what()));
        return out;
    }
}
